/**
 * Override COD name row: drop wide English badge that overlaps label on mobile.
 */ import { Button } from '@components/common/ui/Button.js';
import { toast } from '@components/common/ui/Sonner.js';
import { useCheckout, useCheckoutDispatch } from '@components/frontStore/checkout/CheckoutContext.js';
import { _ } from '@evershop/evershop/lib/locale/translate/_';
import React, { useEffect } from 'react';
export default function CashOnDeliveryMethod({ setting }) {
    const { checkoutSuccessUrl, orderPlaced, orderId, checkoutData } = useCheckout();
    const { registerPaymentComponent } = useCheckoutDispatch();
    useEffect(()=>{
        if (orderPlaced && checkoutData.paymentMethod === 'cod') {
            window.location.href = `${checkoutSuccessUrl}/${orderId}`;
        }
    }, [
        orderPlaced,
        checkoutSuccessUrl,
        orderId,
        checkoutData.paymentMethod
    ]);
    useEffect(()=>{
        registerPaymentComponent('cod', {
            nameRenderer: ()=>/*#__PURE__*/ React.createElement("span", {
                    className: "block w-full min-w-0 break-words leading-snug"
                }, setting.codDisplayName),
            formRenderer: ()=>/*#__PURE__*/ React.createElement("div", {
                    className: "flex justify-center text-muted-foreground"
                }, /*#__PURE__*/ React.createElement("div", {
                    className: "w-full max-w-md px-1 py-3 text-center text-sm sm:w-2/3"
                }, _('Conveniently pay with cash at your doorstep when your order is delivered.'))),
            checkoutButtonRenderer: ()=>{
                const { checkout } = useCheckoutDispatch();
                const { loadingStates, orderPlaced: placed } = useCheckout();
                const handleClick = async (e)=>{
                    e.preventDefault();
                    try {
                        await checkout();
                    } catch (error) {
                        toast.error(error.message || _('Failed to place order. Please try again.'));
                    }
                };
                const isDisabled = loadingStates.placingOrder || placed;
                return /*#__PURE__*/ React.createElement(Button, {
                    variant: 'default',
                    size: 'xl',
                    type: "button",
                    onClick: handleClick,
                    disabled: isDisabled,
                    className: "w-full transition-colors duration-200 disabled:opacity-50 disabled:cursor-not-allowed disabled:bg-primary"
                }, /*#__PURE__*/ React.createElement("span", {
                    className: "flex items-center justify-center space-x-2"
                }, loadingStates.placingOrder ? /*#__PURE__*/ React.createElement(React.Fragment, null, /*#__PURE__*/ React.createElement("svg", {
                    className: "animate-spin -ml-1 mr-3 h-5 w-5 text-white",
                    xmlns: "http://www.w3.org/2000/svg",
                    fill: "none",
                    viewBox: "0 0 24 24"
                }, /*#__PURE__*/ React.createElement("circle", {
                    className: "opacity-25",
                    cx: "12",
                    cy: "12",
                    r: "10",
                    stroke: "currentColor",
                    strokeWidth: "4"
                }), /*#__PURE__*/ React.createElement("path", {
                    className: "opacity-75",
                    fill: "currentColor",
                    d: "M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
                })), /*#__PURE__*/ React.createElement("span", null, _('Placing Order...'))) : placed ? /*#__PURE__*/ React.createElement(React.Fragment, null, /*#__PURE__*/ React.createElement("svg", {
                    className: "w-5 h-5",
                    fill: "currentColor",
                    viewBox: "0 0 24 24"
                }, /*#__PURE__*/ React.createElement("path", {
                    d: "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"
                })), /*#__PURE__*/ React.createElement("span", null, _('Order Placed'))) : /*#__PURE__*/ React.createElement(React.Fragment, null, /*#__PURE__*/ React.createElement("span", null, _('Place Order')), /*#__PURE__*/ React.createElement("svg", {
                    className: "w-5 h-5",
                    fill: "currentColor",
                    viewBox: "0 0 24 24"
                }, /*#__PURE__*/ React.createElement("path", {
                    d: "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"
                })))));
            }
        });
    }, [
        registerPaymentComponent,
        setting.codDisplayName
    ]);
    return null;
}
export const layout = {
    areaId: 'checkoutFormAfter',
    sortOrder: 10
};
export const query = `
  query Query {
    setting {
      codDisplayName
    }
  }
`;
