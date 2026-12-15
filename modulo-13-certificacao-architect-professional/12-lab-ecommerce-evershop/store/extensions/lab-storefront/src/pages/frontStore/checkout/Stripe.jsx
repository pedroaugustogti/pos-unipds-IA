/**
 * Stripe checkout — mobile-safe form (no line-clamp clip; stacked test UI).
 */
import Spinner from '@components/admin/Spinner.js';
import RenderIfTrue from '@components/common/RenderIfTrue.js';
import { Button } from '@components/common/ui/Button.js';
import { toast } from '@components/common/ui/Sonner.js';
import { useCartState } from '@components/frontStore/cart/CartContext.js';
import {
  useCheckout,
  useCheckoutDispatch
} from '@components/frontStore/checkout/CheckoutContext.js';
import { _ } from '@evershop/evershop/lib/locale/translate/_';
import { Elements } from '@stripe/react-stripe-js';
import {
  PaymentElement,
  useElements,
  useStripe
} from '@stripe/react-stripe-js';
import { loadStripe } from '@stripe/stripe-js';
import React, { useEffect, useState } from 'react';
import smallUnit from 'zero-decimal-currencies';

const TestCards = ({ showTestCard, testSuccess, testFailure }) => (
  <div className="mb-3 space-y-2">
    <div className="rounded-md border border-border p-3 box-border space-y-2">
      {showTestCard === 'success' && (
        <div className="space-y-1">
          <div>
            <b>{_('Test success:')}</b>
          </div>
          <div className="text-xs text-muted-foreground break-all">
            Cartão: 4242 4242 4242 4242 · 04/99 · CVC 242
          </div>
        </div>
      )}
      {showTestCard === 'failure' && (
        <div className="space-y-1">
          <div>
            <b>{_('Test failure:')}</b>
          </div>
          <div className="text-xs text-muted-foreground break-all">
            Cartão: 4000 0000 0000 9995 · 04/99 · CVC 242
          </div>
        </div>
      )}
      <div className="space-y-1 border-t border-border pt-2">
        <div className="text-xs font-medium">Pix e Boleto (teste)</div>
        <div className="text-xs text-muted-foreground">
          Use e-mail real (ex.: gmail). Se aparecer CPF/CNPJ, use{' '}
          <span className="whitespace-nowrap">000.000.000-00</span>. Após pagar,
          o Stripe mostra o QR (Pix) ou o boleto — aguarde; não feche a tela.
        </div>
      </div>
    </div>
    <div className="stripe-form-heading flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
      <div className="text-xs text-muted-foreground">
        Cartão · Pix · Boleto · Stripe
      </div>
      <div className="flex flex-wrap gap-2">
        <Button
          onClick={testSuccess}
          title={_('Test success')}
          variant="default"
          size="sm"
          className="flex-1 sm:flex-none"
        >
          {_('Test success')}
        </Button>
        <Button
          onClick={testFailure}
          title={_('Test failure')}
          variant="destructive"
          size="sm"
          className="flex-1 sm:flex-none"
        >
          {_('Test failure')}
        </Button>
      </div>
    </div>
  </div>
);

export function CheckoutForm({
  stripePublishableKey,
  createPaymentIntentApi,
  returnUrl
}) {
  const [clientSecret, setClientSecret] = React.useState('');
  const [showTestCard, setShowTestCard] = useState('success');
  const stripe = useStripe();
  const elements = useElements();
  const {
    cartId,
    orderId,
    orderPlaced,
    checkoutData: { paymentMethod }
  } = useCheckout();
  const {
    data: {
      billingAddress,
      shippingAddress,
      customerFullName,
      customerEmail
    }
  } = useCartState();

  useEffect(() => {
    const validateStripe = async () => {
      if (!stripe || !elements) {
        toast.error(_('Stripe is not loaded. Please try again.'));
        return false;
      }
      const submit = await elements.submit();
      if (submit?.error) {
        toast.error(
          submit.error.message ||
            _('Can not process payment. Please try again later.')
        );
        return false;
      }
      return true;
    };
    if (typeof window !== 'undefined') {
      window.validateStripePayment = validateStripe;
    }
    return () => {
      if (typeof window !== 'undefined') {
        delete window.validateStripePayment;
      }
    };
  }, [stripe, elements]);

  useEffect(() => {
    if (orderId && orderPlaced && paymentMethod === 'stripe') {
      window
        .fetch(createPaymentIntentApi, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ cart_id: cartId, order_id: orderId })
        })
        .then((res) => res.json())
        .then((data) => {
          if (data.error) {
            toast.error(_('Some error occurred. Please try again later.'));
          } else {
            setClientSecret(data.data.clientSecret);
          }
        });
    }
  }, [orderId, orderPlaced]);

  useEffect(() => {
    let cancelled = false;
    const confirmPayment = async () => {
      if (!stripe || !elements || !clientSecret) return;
      // Stripe exige elements.submit() imediatamente antes do confirm
      // (depois de criar o PaymentIntent). O submit do botão fica longe demais
      // (place order + create PI) e o Pix/Boleto falha sem last_payment_error.
      const submit = await elements.submit();
      if (cancelled) return;
      if (submit?.error) {
        toast.error(
          submit.error.message ||
            _('Can not process payment. Please try again later.')
        );
        window.location.href = `${returnUrl}?order_id=${orderId}&payment_intent=${
          clientSecret.split('_secret')[0]
        }`;
        return;
      }
      const payload = await stripe.confirmPayment({
        clientSecret,
        elements,
        confirmParams: {
          return_url: `${returnUrl}?order_id=${orderId}`
        }
      });
      if (cancelled) return;
      if (payload?.error) {
        toast.error(
          payload.error.message ||
            _('Can not process payment. Please try again later.')
        );
        try {
          sessionStorage.setItem(
            'labStripeLastError',
            JSON.stringify({
              at: new Date().toISOString(),
              message: payload.error.message,
              type: payload.error.type,
              code: payload.error.code,
              pi: payload.error.payment_intent?.id,
              status: payload.error.payment_intent?.status
            })
          );
        } catch {
          /* ignore */
        }
        const paymentIntent = payload.error.payment_intent;
        if (paymentIntent?.id) {
          window.location.href = `${returnUrl}?order_id=${orderId}&payment_intent=${paymentIntent.id}`;
        }
      }
    };
    if (orderPlaced && clientSecret) {
      confirmPayment();
    }
    return () => {
      cancelled = true;
    };
  }, [orderPlaced, clientSecret, stripe, elements, returnUrl, orderId]);

  return (
    <>
      <RenderIfTrue condition={!!(stripe && elements)}>
        <div className="stripe-form w-full min-w-0 max-w-full overflow-visible">
          {stripePublishableKey?.startsWith('pk_test') && (
            <TestCards
              showTestCard={showTestCard}
              testSuccess={() => setShowTestCard('success')}
              testFailure={() => setShowTestCard('failure')}
            />
          )}
          <div
            id="payment-element-wrap"
            className="w-full min-w-0 max-w-full overflow-visible [&_iframe]:max-w-full"
          >
            <PaymentElement
              id="payment-element"
              options={{
                layout: 'tabs',
                paymentMethodOrder: ['card', 'pix', 'boleto'],
                defaultValues: {
                  billingDetails: {
                    email: customerEmail || undefined,
                    name:
                      billingAddress?.recipient ||
                      shippingAddress?.recipient ||
                      customerFullName ||
                      undefined,
                    phone:
                      billingAddress?.telephone ||
                      shippingAddress?.telephone ||
                      undefined,
                    address: stripeAddress(
                      billingAddress ?? shippingAddress
                    )
                  }
                }
              }}
            />
          </div>
        </div>
      </RenderIfTrue>
      <RenderIfTrue condition={!stripe || !elements}>
        <div className="flex justify-center p-3">
          <Spinner width={20} height={20} />
        </div>
      </RenderIfTrue>
    </>
  );
}

let stripe;
const stripeLoader = (publishKey) => {
  if (!stripe) {
    // Payment Element UI (Card/Cartão, labels) — pt-BR for the lab storefront
    stripe = loadStripe(publishKey, { locale: 'pt-BR' });
  }
  return stripe;
};

function stripeAddress(address) {
  const area = address?.administrativeArea;
  const isoSuffix = area?.isoCode?.includes('-')
    ? area.isoCode.split('-').pop()
    : undefined;
  const line2 = [
    address?.addressLine2,
    address?.addressLine3,
    address?.dependentLocality?.name
  ]
    .filter(Boolean)
    .join(', ');
  return {
    line1: address?.addressLine1 || '',
    line2: line2 || undefined,
    country: address?.country?.code || '',
    state: isoSuffix || area?.key || '',
    postal_code: address?.postalCode || '',
    city: address?.locality?.name || ''
  };
}

const StripeApp = React.memo(
  ({
    total,
    currency,
    stripePublishableKey,
    returnUrl,
    createPaymentIntentApi,
    stripePaymentMode
  }) => {
    // Congela amount no 1º mount — mudar options remonta Elements e perde o Pix.
    const amountRef = React.useRef(Number(smallUnit(total, currency)));
    const options = React.useMemo(() => {
      const capture =
        stripePaymentMode === 'capture' ? 'automatic_async' : 'manual';
      const base = {
        mode: 'payment',
        locale: 'pt-BR',
        currency: currency.toLowerCase(),
        amount: amountRef.current,
        capture_method: capture
      };
      if (capture === 'automatic_async') {
        return {
          ...base,
          // nome correto na Stripe.js (allowedPaymentMethodTypes não existe)
          paymentMethodTypes: ['card', 'pix', 'boleto']
        };
      }
      return base;
    }, [currency, stripePaymentMode]);
    return (
      <div className="stripe__app w-full min-w-0 max-w-full overflow-visible py-3">
        <Elements stripe={stripeLoader(stripePublishableKey)} options={options}>
          <CheckoutForm
            stripePublishableKey={stripePublishableKey}
            returnUrl={returnUrl}
            createPaymentIntentApi={createPaymentIntentApi}
          />
        </Elements>
      </div>
    );
  }
);

export default function StripeMethod({
  setting,
  cart: { grandTotal, currency },
  returnUrl,
  createPaymentIntentApi
}) {
  const { registerPaymentComponent } = useCheckoutDispatch();

  useEffect(() => {
    registerPaymentComponent('stripe', {
      nameRenderer: () => (
        <span className="block w-full min-w-0 break-words leading-snug">
          {setting.stripeDisplayName}
        </span>
      ),
      formRenderer: () => (
        <StripeApp
          total={grandTotal.value}
          currency={currency}
          stripePublishableKey={setting.stripePublishableKey}
          returnUrl={returnUrl}
          createPaymentIntentApi={createPaymentIntentApi}
          stripePaymentMode={setting.stripePaymentMode}
        />
      ),
      checkoutButtonRenderer: () => {
        const { checkout } = useCheckoutDispatch();
        const { loadingStates, orderPlaced } = useCheckout();
        const handleClick = async (e) => {
          try {
            e.preventDefault();
            const validateStripe = window?.validateStripePayment;
            if (validateStripe) {
              const isValid = await validateStripe();
              if (!isValid) return;
            }
            await checkout();
          } catch (error) {
            toast.error(
              error instanceof Error
                ? error.message
                : _('An unexpected error occurred. Please try again.')
            );
          }
        };
        const isDisabled = loadingStates.placingOrder || orderPlaced;
        return (
          <Button
            variant="default"
            size="xl"
            type="button"
            onClick={handleClick}
            disabled={isDisabled}
            className="w-full disabled:opacity-50 disabled:cursor-not-allowed"
          >
            <span className="flex items-center justify-center space-x-2">
              {loadingStates.placingOrder ? (
                <span>{_('Processing Payment...')}</span>
              ) : orderPlaced ? (
                <span>{_('Order Placed')}</span>
              ) : (
                <span>Efetuar pagamento</span>
              )}
            </span>
          </Button>
        );
      }
    });
  }, [registerPaymentComponent, setting.stripeDisplayName]);

  return null;
}

export const layout = {
  areaId: 'checkoutFormAfter',
  sortOrder: 10
};

export const query = `
  query Query {
    setting {
      stripeDisplayName
      stripePublishableKey
      stripePaymentMode
    }
    cart: myCart {
      grandTotal {
        value
      }
      currency
    }
    returnUrl: url(routeId: "stripeReturn")
    createPaymentIntentApi: url(routeId: "createPaymentIntent")
  }
`;
