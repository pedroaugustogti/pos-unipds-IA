/**
 * Prefill shipping from customer default address; sync RHF + checkoutData + billing.
 */ import Area from '@components/common/Area.js';
import { Card, CardContent, CardHeader, CardTitle } from '@components/common/ui/Card.js';
import { toast } from '@components/common/ui/Sonner.js';
import { useCartDispatch, useCartState } from '@components/frontStore/cart/CartContext.js';
import { useCheckout, useCheckoutDispatch } from '@components/frontStore/checkout/CheckoutContext.js';
import { ShippingMethods } from '@components/frontStore/checkout/shipment/ShippingMethods.js';
import { AddressFormLoadingSkeleton } from '@components/frontStore/customer/address/addressForm/AddressFormLoadingSkeleton.js';
import CustomerAddressForm from '@components/frontStore/customer/address/addressForm/Index.js';
import { geographicFieldsReady, requoteKey, requoteParamsFor, serverAddressErrors, storedRequoteParams } from '@components/frontStore/customer/address/addressFormLogic.js';
import { useAddressSchema } from '@components/frontStore/customer/address/useAddressSchema.js';
import { useCustomer } from '@components/frontStore/customer/CustomerContext.js';
import { _ } from '@evershop/evershop/lib/locale/translate/_';
import React, { useCallback, useEffect, useMemo, useRef } from 'react';
import { useWatch } from 'react-hook-form';
import { useQuery } from 'urql';
import { CepAutofill } from './CepAutofill.js';
const CUSTOMER_ADDRESSES_QUERY = `
  query LabCheckoutPrefillAddresses {
    currentCustomer {
      uuid
      addresses {
        uuid
        isDefault
        recipient
        givenName
        familyName
        organization
        addressLine1
        addressLine2
        addressLine3
        postalCode
        sortingCode
        telephone
        extra
        country { code name }
        administrativeArea { key name }
        locality { key name }
        dependentLocality { key name }
      }
    }
  }
`;
function pickDefaultAddress(addresses) {
    if (!Array.isArray(addresses) || addresses.length === 0) return null;
    return addresses.find((a)=>a.isDefault) || addresses[0];
}
/** GraphQL Address → flat keys the checkout API / RHF expect. */ function toFlatAddress(address) {
    if (!address) return null;
    const extra = address.extra && typeof address.extra === 'object' ? address.extra : {};
    return {
        recipient: address.recipient || '',
        given_name: address.givenName || '',
        family_name: address.familyName || '',
        organization: address.organization || '',
        address_line_1: address.addressLine1 || '',
        address_line_2: address.addressLine2 || '',
        address_line_3: address.addressLine3 || '',
        dependent_locality: address.dependentLocality?.key || '',
        locality: address.locality?.key || '',
        administrative_area: address.administrativeArea?.key || '',
        postal_code: address.postalCode || '',
        sorting_code: address.sortingCode || '',
        country: address.country?.code || '',
        telephone: address.telephone || '',
        ...extra
    };
}
function formAddressIncomplete(values) {
    if (!values || typeof values !== 'object') return true;
    return !(values.recipient && values.telephone && values.address_line_1 && values.locality && values.administrative_area && values.postal_code && values.country);
}
export function Shipment() {
    const { data: { shippingAddress, billingAddress, noShippingRequired, availableShippingMethods, shippingMethod: selectedShippingMethod }, loadingStates: { fetchingShippingMethods } } = useCartState();
    const { addShippingAddress, addBillingAddress, addShippingMethod, fetchAvailableShippingMethods } = useCartDispatch();
    const { form } = useCheckout();
    const { updateCheckoutData } = useCheckoutDispatch();
    const { customer } = useCustomer();
    const watchedShippingAddress = useWatch({
        control: form.control,
        name: 'shippingAddress'
    });
    const dirtyFields = form.formState.dirtyFields;
    const debounceTimeoutRef = useRef(null);
    const appliedSavedRef = useRef(false);
    const syncedFlatRef = useRef(null);
    const fetchedForCartRef = useRef(null);
    const autoSelectedMethodRef = useRef(null);
    const [addrResult] = useQuery({
        query: CUSTOMER_ADDRESSES_QUERY,
        pause: !customer || noShippingRequired
    });
    const savedDefault = useMemo(()=>pickDefaultAddress(addrResult.data?.currentCustomer?.addresses), [
        addrResult.data
    ]);
    const addressForForm = shippingAddress || savedDefault || null;
    const waitingSaved = Boolean(customer) && !shippingAddress && !noShippingRequired && (addrResult.fetching || !addrResult.data && !addrResult.error);
    const { schema } = useAddressSchema(watchedShippingAddress?.country || addressForForm?.country?.code || null, 'shipping');
    const lastFetchParamsRef = useRef(requoteKey(storedRequoteParams(shippingAddress)));
    const syncFlatIntoFormAndCheckout = useCallback((source)=>{
        const flat = toFlatAddress(source);
        if (!flat?.country || !flat.address_line_1) return null;
        const syncKey = [
            flat.country,
            flat.postal_code,
            flat.address_line_1,
            flat.recipient,
            flat.telephone
        ].join('|');
        if (syncedFlatRef.current === syncKey) return flat;
        for (const [id, value] of Object.entries(flat)){
            form.setValue(`shippingAddress.${id}`, value ?? '', {
                shouldDirty: false,
                shouldValidate: false
            });
        }
        updateCheckoutData({
            shippingAddress: flat,
            billingAddress: flat
        });
        syncedFlatRef.current = syncKey;
        return flat;
    }, [
        form,
        updateCheckoutData
    ]);
    // Apply saved default → cart shipping + billing, form, checkoutData, methods
    useEffect(()=>{
        if (noShippingRequired || !savedDefault?.uuid) return;
        if (appliedSavedRef.current) return;
        // Cart already has shipping: still sync form/checkout/billing once
        if (shippingAddress) {
            appliedSavedRef.current = true;
            syncFlatIntoFormAndCheckout(shippingAddress);
            (async ()=>{
                try {
                    if (!billingAddress) {
                        await addBillingAddress({
                            customerAddressUuid: savedDefault.uuid
                        });
                    }
                } catch  {
                /* billing may already exist / race */ }
            })();
            return;
        }
        appliedSavedRef.current = true;
        (async ()=>{
            try {
                const flat = syncFlatIntoFormAndCheckout(savedDefault);
                await addShippingAddress({
                    customerAddressUuid: savedDefault.uuid
                });
                await addBillingAddress({
                    customerAddressUuid: savedDefault.uuid
                });
                if (flat) {
                    updateCheckoutData({
                        shippingAddress: flat,
                        billingAddress: flat
                    });
                }
                const params = storedRequoteParams(savedDefault);
                if (params) {
                    const key = requoteKey(params);
                    lastFetchParamsRef.current = key;
                    fetchedForCartRef.current = key;
                    await fetchAvailableShippingMethods(params);
                }
            } catch (error) {
                appliedSavedRef.current = false;
                syncedFlatRef.current = null;
                toast.error(error instanceof Error ? error.message : _('Failed to update shipment'));
            }
        })();
    }, [
        noShippingRequired,
        shippingAddress,
        billingAddress,
        savedDefault,
        addShippingAddress,
        addBillingAddress,
        fetchAvailableShippingMethods,
        syncFlatIntoFormAndCheckout,
        updateCheckoutData
    ]);
    // Guest / no address book: sync cart shipping into form when present
    useEffect(()=>{
        if (noShippingRequired || !shippingAddress || customer) return;
        syncFlatIntoFormAndCheckout(shippingAddress);
    }, [
        noShippingRequired,
        shippingAddress,
        customer,
        syncFlatIntoFormAndCheckout
    ]);
    // Keep form filled if RHF lost values after remount (prefill visual only)
    useEffect(()=>{
        if (noShippingRequired || !addressForForm) return;
        if (!formAddressIncomplete(form.getValues('shippingAddress'))) return;
        if (dirtyFields.shippingAddress) return;
        syncFlatIntoFormAndCheckout(addressForForm);
    }, [
        noShippingRequired,
        addressForForm,
        form,
        dirtyFields.shippingAddress,
        syncFlatIntoFormAndCheckout
    ]);
    // Cart already has address — load methods once
    useEffect(()=>{
        if (noShippingRequired || !shippingAddress) return;
        const params = storedRequoteParams(shippingAddress);
        const key = requoteKey(params);
        if (!params || !key || fetchedForCartRef.current === key) return;
        fetchedForCartRef.current = key;
        lastFetchParamsRef.current = key;
        fetchAvailableShippingMethods(params).catch(()=>{
            fetchedForCartRef.current = null;
        });
    }, [
        noShippingRequired,
        shippingAddress,
        fetchAvailableShippingMethods
    ]);
    useEffect(()=>{
        const fetchShippingMethods = async ()=>{
            try {
                const params = requoteParamsFor(schema, form.getValues('shippingAddress'));
                if (!params) return;
                const key = requoteKey(params);
                if (lastFetchParamsRef.current === key) return;
                lastFetchParamsRef.current = key;
                await fetchAvailableShippingMethods(params);
            } catch (error) {
                toast.error(error instanceof Error ? error.message : _('Failed to update shipment'));
            }
        };
        if (watchedShippingAddress && dirtyFields.shippingAddress) {
            if (debounceTimeoutRef.current) {
                clearTimeout(debounceTimeoutRef.current);
            }
            debounceTimeoutRef.current = setTimeout(()=>{
                fetchShippingMethods();
            }, 800);
        }
        return ()=>{
            if (debounceTimeoutRef.current) {
                clearTimeout(debounceTimeoutRef.current);
            }
        };
    }, [
        watchedShippingAddress,
        dirtyFields.shippingAddress,
        schema
    ]);
    const updateShipment = useCallback(async (method)=>{
        try {
            // Prefill may be visual-only; force flat values into RHF before validate
            if (formAddressIncomplete(form.getValues('shippingAddress')) && addressForForm) {
                syncFlatIntoFormAndCheckout(addressForForm);
            }
            const validate = await form.trigger('shippingAddress');
            if (!validate) return false;
            const nextAddress = form.getValues('shippingAddress');
            if (!method.providerCode) {
                throw new Error(`Shipping method "${method.code}" is missing providerCode — refusing to guess.`);
            }
            await addShippingAddress(nextAddress);
            if (!billingAddress) {
                await addBillingAddress(nextAddress);
            }
            await addShippingMethod(method.code, method.name, method.providerCode);
            form.setValue('shippingMethod', method.code, {
                shouldDirty: false,
                shouldValidate: false
            });
            updateCheckoutData({
                shippingAddress: nextAddress,
                billingAddress: nextAddress,
                shippingMethod: method.code,
                shippingProvider: method.providerCode
            });
            return true;
        } catch (error) {
            const { applied, unassigned } = serverAddressErrors(error, 'shippingAddress', (name, err)=>form.setError(name, err));
            toast.error(applied > 0 ? _('Please check the highlighted fields') : unassigned[0] ?? (error instanceof Error ? error.message : _('Failed to update shipment')));
            return false;
        }
    }, [
        form,
        addressForForm,
        billingAddress,
        addShippingAddress,
        addBillingAddress,
        addShippingMethod,
        syncFlatIntoFormAndCheckout,
        updateCheckoutData
    ]);
    // Pré-seleciona o frete mais barato ao chegar no checkout (empate → 1º da lista)
    useEffect(()=>{
        if (noShippingRequired || fetchingShippingMethods) return;
        const methods = (availableShippingMethods || []).filter((m)=>m?.code && m?.providerCode);
        if (!methods.length) return;
        // Já tem seleção válida → não sobrescreve escolha manual
        if (selectedShippingMethod && methods.some((m)=>m.code === selectedShippingMethod)) {
            autoSelectedMethodRef.current = selectedShippingMethod;
            return;
        }
        const cheapest = methods.reduce((best, m)=>{
            const cost = Number(m.cost?.value ?? Number.POSITIVE_INFINITY);
            const bestCost = Number(best.cost?.value ?? Number.POSITIVE_INFINITY);
            return cost < bestCost ? m : best;
        }, methods[0]);
        if (!cheapest?.code) return;
        if (autoSelectedMethodRef.current === cheapest.code) return;
        if (formAddressIncomplete(form.getValues('shippingAddress')) && !addressForForm) {
            return;
        }
        autoSelectedMethodRef.current = cheapest.code;
        updateShipment(cheapest).then((ok)=>{
            if (!ok) autoSelectedMethodRef.current = null;
        });
    }, [
        noShippingRequired,
        fetchingShippingMethods,
        availableShippingMethods,
        selectedShippingMethod,
        addressForForm,
        form,
        updateShipment
    ]);
    if (noShippingRequired) {
        return null;
    }
    const formKey = addressForForm?.uuid || addressForForm?.addressLine1 || shippingAddress?.addressLine1 || 'empty';
    return /*#__PURE__*/ React.createElement(React.Fragment, null, /*#__PURE__*/ React.createElement(Area, {
        id: "checkoutShipmentBefore"
    }), /*#__PURE__*/ React.createElement("div", {
        className: "checkout__shipment space-y-6 mt-6"
    }, /*#__PURE__*/ React.createElement(Card, {
        className: "rounded-lg border border-border shadow-none ring-0 transition-all overflow-hidden duration-200"
    }, /*#__PURE__*/ React.createElement(CardHeader, null, /*#__PURE__*/ React.createElement(CardTitle, null, /*#__PURE__*/ React.createElement("div", {
        className: "flex items-center gap-3"
    }, /*#__PURE__*/ React.createElement("span", {
        className: "flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-primary text-sm font-semibold text-primary-foreground"
    }, "2"), /*#__PURE__*/ React.createElement("span", {
        className: "text-base font-semibold"
    }, _('Shipping Address'))))), /*#__PURE__*/ React.createElement(CardContent, null, waitingSaved ? /*#__PURE__*/ React.createElement(AddressFormLoadingSkeleton, null) : /*#__PURE__*/ React.createElement(React.Fragment, null, /*#__PURE__*/ React.createElement(CustomerAddressForm, {
        key: formKey,
        surface: "shipping",
        namePrefix: "shippingAddress",
        address: addressForForm
    }), /*#__PURE__*/ React.createElement(CepAutofill, {
        namePrefix: "shippingAddress"
    })))), /*#__PURE__*/ React.createElement(Area, {
        id: "checkoutShippingMethodsBefore",
        noOuter: true
    }), /*#__PURE__*/ React.createElement(ShippingMethods, {
        methods: availableShippingMethods?.map((method)=>({
                ...method,
                isSelected: method.code === selectedShippingMethod
            })),
        shippingAddress: shippingAddress || addressForForm,
        addressReady: geographicFieldsReady(schema, watchedShippingAddress ?? form.getValues('shippingAddress')),
        onSelect: updateShipment,
        isLoading: fetchingShippingMethods || waitingSaved
    }), /*#__PURE__*/ React.createElement(Area, {
        id: "checkoutShippingMethodsAfter",
        noOuter: true
    })), /*#__PURE__*/ React.createElement(Area, {
        id: "checkoutShipmentAfter"
    }));
}
