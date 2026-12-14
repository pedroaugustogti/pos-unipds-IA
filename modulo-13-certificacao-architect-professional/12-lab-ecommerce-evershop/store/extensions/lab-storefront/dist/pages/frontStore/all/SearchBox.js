/**
 * Override core SearchBox: lupa abre input inline + autocomplete
 * (sem overlay fullscreen).
 */ import { Image } from '@components/common/Image.js';
import { InputGroup, InputGroupAddon, InputGroupInput } from '@components/common/ui/InputGroup.js';
import { _ } from '@evershop/evershop/lib/locale/translate/_';
import { Search, X } from 'lucide-react';
import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useClient } from 'urql';
const PRODUCT_FRAGMENT = `
  fragment Product on Product {
    productId
    name
    sku
    price {
      regular { value text }
      special { value text }
    }
    image { url alt }
    url
    inventory { isInStock }
  }
`;
const SEARCH_PRODUCTS_QUERY = `
  query Query($filters: [FilterInput]) {
    products(filters: $filters) {
      items { ...Product }
    }
  }
`;
export default function SearchBox({ searchPageUrl }) {
    const InputRef = useRef(null);
    const boxRef = useRef(null);
    const searchTimeoutRef = useRef(null);
    const client = useClient();
    const [keyword, setKeyword] = useState('');
    const [open, setOpen] = useState(false);
    const [results, setResults] = useState([]);
    const [loading, setLoading] = useState(false);
    const [showResults, setShowResults] = useState(false);
    const minLen = 3;
    const maxResults = 10;
    const delay = 300;
    useEffect(()=>{
        const url = new URL(window.location.href);
        setKeyword(url.searchParams.get('keyword') || '');
    }, []);
    useEffect(()=>{
        if (open) InputRef.current?.focus();
    }, [
        open
    ]);
    useEffect(()=>{
        if (!open) return undefined;
        const onDoc = (e)=>{
            if (boxRef.current && !boxRef.current.contains(e.target)) {
                setOpen(false);
                setShowResults(false);
            }
        };
        const onKey = (e)=>{
            if (e.key === 'Escape') {
                setOpen(false);
                setShowResults(false);
            }
        };
        document.addEventListener('mousedown', onDoc);
        document.addEventListener('keydown', onKey);
        return ()=>{
            document.removeEventListener('mousedown', onDoc);
            document.removeEventListener('keydown', onKey);
        };
    }, [
        open
    ]);
    const performSearch = useCallback(async (query)=>{
        if (query.length < minLen) {
            setResults([]);
            setShowResults(false);
            return;
        }
        setLoading(true);
        try {
            // name+like = ILIKE %q% (substring). keyword usa FTS e exige
            // palavra inteira (ex.: "stainles" falha, "stainless" passa).
            const result = await client.query(`${PRODUCT_FRAGMENT}${SEARCH_PRODUCTS_QUERY}`, {
                filters: [
                    {
                        key: 'name',
                        operation: 'like',
                        value: query
                    },
                    {
                        key: 'limit',
                        operation: 'eq',
                        value: `${maxResults}`
                    }
                ]
            }).toPromise();
            const items = result.data?.products?.items || [];
            setResults(items.map((p)=>({
                    id: p.productId,
                    title: p.name,
                    url: p.url,
                    image: p.image?.url,
                    price: p.price?.special?.text || p.price?.regular?.text
                })));
            setShowResults(true);
        } catch  {
            setResults([]);
        } finally{
            setLoading(false);
        }
    }, [
        client
    ]);
    const onChange = (value)=>{
        setKeyword(value);
        if (searchTimeoutRef.current) clearTimeout(searchTimeoutRef.current);
        searchTimeoutRef.current = setTimeout(()=>performSearch(value), delay);
    };
    const goSearchPage = ()=>{
        const url = new URL(searchPageUrl, window.location.origin);
        url.searchParams.set('keyword', keyword);
        window.location.href = url.toString();
    };
    const onSelect = (item)=>{
        if (item.url) window.location.href = item.url;
        else {
            const url = new URL(searchPageUrl, window.location.origin);
            url.searchParams.set('keyword', item.title);
            window.location.href = url.toString();
        }
    };
    return /*#__PURE__*/ React.createElement("div", {
        className: "search__box relative flex items-center",
        ref: boxRef
    }, !open && /*#__PURE__*/ React.createElement("button", {
        type: "button",
        "aria-label": _('Search'),
        className: "search__icon inline-flex items-center rounded-md p-2 text-foreground/80 hover:bg-muted hover:text-foreground",
        onClick: ()=>setOpen(true)
    }, /*#__PURE__*/ React.createElement(Search, {
        className: "h-5 w-5"
    })), open && /*#__PURE__*/ React.createElement("div", {
        className: "search__inline relative z-50 w-[min(18rem,70vw)] sm:w-72"
    }, /*#__PURE__*/ React.createElement(InputGroup, {
        className: "bg-background"
    }, /*#__PURE__*/ React.createElement(InputGroupAddon, null, /*#__PURE__*/ React.createElement(Search, {
        className: "h-4 w-4"
    })), /*#__PURE__*/ React.createElement(InputGroupInput, {
        ref: InputRef,
        placeholder: _('Search'),
        value: keyword,
        onChange: (e)=>onChange(e.target.value),
        onKeyDown: (e)=>{
            if (e.key === 'Enter') {
                e.preventDefault();
                setShowResults(false);
                goSearchPage();
            }
        },
        onFocus: ()=>{
            if (keyword.length >= minLen && results.length) setShowResults(true);
        },
        enterKeyHint: "search",
        className: "w-full focus:outline-none",
        autoComplete: "off"
    }), /*#__PURE__*/ React.createElement(InputGroupAddon, {
        align: "inline-end"
    }, /*#__PURE__*/ React.createElement("button", {
        type: "button",
        "aria-label": _('Close'),
        className: "p-1 text-muted-foreground hover:text-foreground",
        onClick: ()=>{
            setOpen(false);
            setShowResults(false);
        }
    }, /*#__PURE__*/ React.createElement(X, {
        className: "h-4 w-4"
    })))), showResults && /*#__PURE__*/ React.createElement("div", {
        className: "search__results absolute left-0 right-0 top-full mt-1 max-h-64 overflow-y-auto rounded-md border border-border bg-background shadow-lg"
    }, loading && /*#__PURE__*/ React.createElement("div", {
        className: "p-3 text-center text-sm text-muted-foreground"
    }, _('Searching...')), !loading && results.length === 0 && /*#__PURE__*/ React.createElement("div", {
        className: "p-3 text-center text-sm text-muted-foreground"
    }, _('No results found for “{query}”').replace('{query}', keyword)), !loading && results.map((r)=>/*#__PURE__*/ React.createElement("button", {
            key: r.id,
            type: "button",
            className: "flex w-full items-center gap-3 border-b border-border p-2.5 text-left last:border-b-0 hover:bg-muted",
            onClick: ()=>onSelect(r)
        }, r.image ? /*#__PURE__*/ React.createElement(Image, {
            src: r.image,
            alt: r.title,
            width: 40,
            height: 40,
            className: "h-10 w-10 shrink-0 rounded object-cover"
        }) : null, /*#__PURE__*/ React.createElement("span", {
            className: "min-w-0 flex-1"
        }, /*#__PURE__*/ React.createElement("span", {
            className: "block truncate text-sm font-medium"
        }, r.title), r.price ? /*#__PURE__*/ React.createElement("span", {
            className: "block text-xs text-muted-foreground"
        }, r.price) : null))))));
}
export const layout = {
    areaId: 'headerMiddleRight',
    sortOrder: 5
};
export const query = `
  query Query {
    searchPageUrl: url(routeId: "catalogSearch")
  }
`;
