/**
 * Mobile fix: ItemDescription defaults to line-clamp-2 (overflow:hidden),
 * which clips Stripe PaymentElement iframes on narrow viewports.
 */ import { Item, ItemContent, ItemDescription, ItemTitle } from '@components/common/ui/Item.js';
import { RadioGroup, RadioGroupItem } from '@components/common/ui/RadioGroup.js';
import { Skeleton } from '@components/common/ui/Skeleton.js';
import { useCheckout } from '@components/frontStore/checkout/CheckoutContext.js';
import { _ } from '@evershop/evershop/lib/locale/translate/_';
import React from 'react';
function PaymentMethodSkeleton() {
    return /*#__PURE__*/ React.createElement("div", {
        className: "payment-method-skeleton"
    }, [
        1,
        2,
        3,
        4
    ].map((index)=>/*#__PURE__*/ React.createElement("div", {
            key: index,
            className: "border border-border rounded-lg p-4 mb-3 animate-pulse"
        }, /*#__PURE__*/ React.createElement("div", {
            className: "flex items-center justify-between"
        }, /*#__PURE__*/ React.createElement("div", {
            className: "flex items-center space-x-3"
        }, /*#__PURE__*/ React.createElement(Skeleton, {
            className: "w-4 h-4"
        }), /*#__PURE__*/ React.createElement("div", {
            className: "space-y-2"
        }, /*#__PURE__*/ React.createElement(Skeleton, {
            className: "h-4 w-20"
        }), /*#__PURE__*/ React.createElement(Skeleton, {
            className: "h-3 w-40"
        }))), /*#__PURE__*/ React.createElement("div", {
            className: "text-right space-y-1"
        }, /*#__PURE__*/ React.createElement(Skeleton, {
            className: "h-3 w-12"
        }), /*#__PURE__*/ React.createElement(Skeleton, {
            className: "h-4 w-16"
        }))))));
}
export function PaymentMethods({ methods, isLoading }) {
    const { form, registeredPaymentComponents } = useCheckout();
    const { formState, watch, setValue } = form;
    const selectedPaymentMethod = watch('paymentMethod');
    const getPaymentComponent = (methodCode)=>registeredPaymentComponents[methodCode] || null;
    const renderComponent = (component, props)=>component ? /*#__PURE__*/ React.createElement(component, props) : null;
    return /*#__PURE__*/ React.createElement("div", {
        className: "checkout-payment-methods min-w-0"
    }, /*#__PURE__*/ React.createElement(Item, {
        className: "px-0 py-0 items-start overflow-visible"
    }, /*#__PURE__*/ React.createElement(ItemContent, {
        className: "gap-2 min-w-0 overflow-visible"
    }, /*#__PURE__*/ React.createElement(ItemTitle, {
        className: "line-clamp-none"
    }, _('Pick a payment method')), /*#__PURE__*/ React.createElement(ItemDescription, {
        className: "text-inherit line-clamp-none overflow-visible max-w-none"
    }, isLoading ? /*#__PURE__*/ React.createElement(PaymentMethodSkeleton, null) : /*#__PURE__*/ React.createElement(React.Fragment, null, /*#__PURE__*/ React.createElement("div", {
        className: "payment-methods-list min-w-0 overflow-visible"
    }, methods?.length === 0 ? /*#__PURE__*/ React.createElement("div", {
        className: "text-muted-foreground text-center py-8"
    }, /*#__PURE__*/ React.createElement("div", {
        className: "mb-2"
    }, _('No payment methods available'))) : /*#__PURE__*/ React.createElement(RadioGroup, {
        className: "w-full min-w-0",
        value: selectedPaymentMethod ?? '',
        onValueChange: (value)=>{
            setValue('paymentMethod', value);
        }
    }, methods.map((method)=>{
        const isSelected = selectedPaymentMethod === method.code;
        const component = getPaymentComponent(method.code);
        return /*#__PURE__*/ React.createElement(Item, {
            key: method.code,
            variant: "outline",
            onClick: (e)=>{
                if (e.target.closest('input, button, a, select, textarea, iframe, [role="radio"], .StripeElement, #payment-element')) {
                    return;
                }
                if (!isSelected) {
                    setValue('paymentMethod', method.code);
                }
            },
            className: `cursor-pointer items-start overflow-visible min-w-0 ${isSelected ? 'border-primary' : ''}`
        }, /*#__PURE__*/ React.createElement(ItemContent, {
            className: "min-w-0 w-full overflow-visible"
        }, /*#__PURE__*/ React.createElement(ItemTitle, {
            className: "w-full max-w-full line-clamp-none"
        }, /*#__PURE__*/ React.createElement("label", {
            className: "flex items-center gap-3 w-full min-w-0 cursor-pointer"
        }, /*#__PURE__*/ React.createElement(RadioGroupItem, {
            id: `payment-method-${method.code}`,
            value: method.code
        }), /*#__PURE__*/ React.createElement("span", {
            className: "min-w-0 flex-1 select-none break-words"
        }, component?.nameRenderer ? renderComponent(component.nameRenderer, {
            isSelected
        }) : _(method.name)))), component?.formRenderer && isSelected && /*#__PURE__*/ React.createElement(ItemDescription, {
            className: "text-inherit line-clamp-none overflow-visible max-w-none w-full min-w-0 mt-2"
        }, renderComponent(component.formRenderer, {
            isSelected
        }))));
    }))), formState.errors.paymentMethod && /*#__PURE__*/ React.createElement("div", {
        className: "text-destructive text-sm mt-2"
    }, formState.errors.paymentMethod?.message?.toString() || _('Please select a payment method')))))));
}
