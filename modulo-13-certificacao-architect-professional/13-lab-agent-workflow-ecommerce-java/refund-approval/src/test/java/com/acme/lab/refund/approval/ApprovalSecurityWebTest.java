package com.acme.lab.refund.approval;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import com.acme.lab.refund.approval.login.ApprovalLoginController;
import com.acme.lab.refund.approval.login.ApprovalLoginProperties;
import com.acme.lab.refund.approval.login.LoginCodeService;
import com.acme.lab.refund.approval.login.LoginCodeService.SendOutcome;
import com.acme.lab.refund.approval.login.LoginCodeService.VerifyOutcome;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Fluxo HTTP de segurança: redirecionamento para o login, abertura de sessão e acesso à aprovação. */
@WebMvcTest(controllers = {ApprovalLoginController.class, ApprovalController.class})
@Import(ApprovalSecurityConfig.class)
class ApprovalSecurityWebTest {

  private static final String ID = "6f1c2b3a-4d5e-4f60-8172-93a4b5c6d7e8";
  private static final String APPROVAL_PAGE = "/approvals/" + ID + "?a=tokA&r=tokR";

  @Autowired private MockMvc mvc;
  @MockitoBean private LoginCodeService codes;
  @MockitoBean private ApprovalService approvals;

  @TestConfiguration
  static class Beans {
    @Bean
    ApprovalLoginProperties approvalLoginProperties() {
      return new ApprovalLoginProperties("aprovador@example.test", Duration.ofMinutes(10), 5, 3, Duration.ofMinutes(15));
    }
  }

  @Test
  void approvalPageWithoutSessionGoesToLoginKeepingTheDestination() throws Exception {
    mvc.perform(get(APPROVAL_PAGE))
        .andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("/login?next=*"));
  }

  @Test
  void correctCodeOpensASessionAndReturnsToTheApprovalPage() throws Exception {
    when(codes.verify(eq("123456"), any())).thenReturn(VerifyOutcome.OK);

    var result =
        mvc.perform(
                post("/login/verify")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("code", "123456")
                    .param("next", APPROVAL_PAGE))
            .andExpect(status().isSeeOther())
            .andExpect(header().string("Location", APPROVAL_PAGE))
            .andReturn();

    MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
    // Com a sessão aberta, a página de aprovação responde (o serviço devolve sem registro: 404), sem voltar ao login.
    when(approvals.review(any(), anyString(), anyString(), any())).thenReturn(mock(ApprovalService.Review.class));
    mvc.perform(get(APPROVAL_PAGE).session(session)).andExpect(status().isNotFound());
  }

  @Test
  void wrongCodeDoesNotOpenASession() throws Exception {
    when(codes.verify(eq("000000"), any())).thenReturn(VerifyOutcome.INVALID);

    mvc.perform(
            post("/login/verify")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("code", "000000")
                .param("next", APPROVAL_PAGE))
        .andExpect(status().isUnauthorized())
        .andExpect(header().doesNotExist("Location"));

    mvc.perform(get(APPROVAL_PAGE)).andExpect(status().isFound());
  }

  @Test
  void lockedCodeAsksForANewOne() throws Exception {
    when(codes.verify(eq("123123"), any())).thenReturn(VerifyOutcome.LOCKED);

    mvc.perform(
            post("/login/verify")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("code", "123123")
                .param("next", APPROVAL_PAGE))
        .andExpect(status().isForbidden())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("excesso de erros")));
  }

  @Test
  void externalDestinationIsIgnoredAfterLogin() throws Exception {
    when(codes.verify(eq("123456"), any())).thenReturn(VerifyOutcome.OK);

    mvc.perform(
            post("/login/verify")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("code", "123456")
                .param("next", "https://evil.example/approvals/" + ID))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist("Location"))
        .andExpect(header().doesNotExist("Set-Cookie"));
  }

  @Test
  void sendingTheCodeShowsTheEntryForm() throws Exception {
    when(codes.sendCode(any())).thenReturn(SendOutcome.SENT);

    mvc.perform(
            post("/login/code")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("next", APPROVAL_PAGE))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"code\"")));
  }
}
