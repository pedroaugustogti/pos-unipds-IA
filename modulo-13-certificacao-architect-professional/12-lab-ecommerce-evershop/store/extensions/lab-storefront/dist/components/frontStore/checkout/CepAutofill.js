/**
 * ViaCEP autofill when shippingAddress.postal_code is a valid BR CEP.
 * Status is transient (only while filling) — never sticks under the address.
 */ import React, { useEffect, useRef, useState } from 'react';
import { useWatch } from 'react-hook-form';
import { useCheckout } from '@components/frontStore/checkout/CheckoutContext.js';
const CEP_RE = /^\d{5}-?\d{3}$/;
function digitsOnly(value) {
    return String(value || '').replace(/\D/g, '');
}
function normalizeCep(value) {
    const d = digitsOnly(value);
    if (d.length !== 8) return '';
    return `${d.slice(0, 5)}-${d.slice(5)}`;
}
export function CepAutofill({ namePrefix = 'shippingAddress' }) {
    const { form } = useCheckout();
    const postalPath = `${namePrefix}.postal_code`;
    const postalCode = useWatch({
        control: form.control,
        name: postalPath
    });
    const lastFetched = useRef('');
    const clearTimer = useRef(null);
    const [status, setStatus] = useState('');
    const flashStatus = (msg, ms = 3500)=>{
        if (clearTimer.current) clearTimeout(clearTimer.current);
        setStatus(msg);
        if (!msg) return;
        clearTimer.current = setTimeout(()=>{
            setStatus((current)=>current === msg ? '' : current);
        }, ms);
    };
    useEffect(()=>{
        return ()=>{
            if (clearTimer.current) clearTimeout(clearTimer.current);
        };
    }, []);
    useEffect(()=>{
        const raw = String(postalCode || '').trim();
        if (!CEP_RE.test(raw)) {
            flashStatus('');
            return undefined;
        }
        const cep = normalizeCep(raw);
        if (!cep || lastFetched.current === cep) return undefined;
        // Endereço já completo (ex.: endereço salvo) → não consulta de novo
        const values = form.getValues(namePrefix) || {};
        if (values.address_line_1 && values.locality && values.administrative_area) {
            lastFetched.current = cep;
            flashStatus('');
            return undefined;
        }
        const controller = new AbortController();
        const timer = setTimeout(async ()=>{
            try {
                flashStatus('buscando…', 15000);
                const res = await fetch(`https://viacep.com.br/ws/${digitsOnly(cep)}/json/`, {
                    signal: controller.signal
                });
                if (!res.ok) throw new Error('ViaCEP HTTP ' + res.status);
                const data = await res.json();
                if (data?.erro) {
                    lastFetched.current = cep;
                    flashStatus('CEP não encontrado');
                    return;
                }
                lastFetched.current = cep;
                const set = (id, value)=>{
                    if (value === undefined || value === null || value === '') return;
                    form.setValue(`${namePrefix}.${id}`, value, {
                        shouldDirty: true,
                        shouldValidate: true
                    });
                };
                form.setValue(postalPath, cep, {
                    shouldDirty: true,
                    shouldValidate: true
                });
                set('address_line_1', data.logradouro || undefined);
                set('dependent_locality', data.bairro || undefined);
                set('locality', data.localidade || undefined);
                if (data.uf) {
                    set('administrative_area', `BR-${String(data.uf).toUpperCase()}`);
                }
                flashStatus('endereço preenchido', 2500);
            } catch (err) {
                if (err?.name === 'AbortError') return;
                lastFetched.current = cep;
                flashStatus('falha ao consultar CEP');
            }
        }, 450);
        return ()=>{
            clearTimeout(timer);
            controller.abort();
        };
    }, [
        postalCode,
        form,
        namePrefix,
        postalPath
    ]);
    if (!status) return null;
    return /*#__PURE__*/ React.createElement("p", {
        className: "text-xs text-muted-foreground mt-2",
        role: "status",
        "aria-live": "polite"
    }, "CEP: ", status);
}
export default CepAutofill;
