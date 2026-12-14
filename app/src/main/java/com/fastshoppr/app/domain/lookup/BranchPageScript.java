/*
 * FastShoppr
 *
 * Copyright (c) 2026 Hardy Cherry. All rights reserved.
 *
 * This source code is made available for viewing only.
 * No permission is granted to use, copy, modify, merge, publish,
 * distribute, sublicense, sell, or create derivative works from this
 * software, in whole or in part, for any purpose.
 */
package com.fastshoppr.app.domain.lookup;

/** JavaScript evaluated in the branch-picker WebView; keeps the DOM detail out of the UI layer. */
public final class BranchPageScript {

  /**
   * Runs in the WebView. Prefer schema.org data, then retailer headings/meta tags, then the page
   * title. Never reads cookies, credentials, or coordinates.
   */
  public static final String SCRIPT =
      "(function(){"
          + "function clean(v){return v==null?'':String(v).replace(/\\s+/g,' ').trim();}"
          + "function meta(key){var e=document.querySelector('meta[property=\"'+key+'\"]')"
          + "||document.querySelector('meta[name=\"'+key+'\"]');return e?clean(e.content):'';}"
          + "function address(a){if(!a)return {};if(typeof a==='string')return {street:a};"
          + "var p=a.postalAddress||a.address||a;return {street:clean(p.streetAddress),"
          + "city:clean(p.addressLocality),state:clean(p.addressRegion),"
          + "postal:clean(p.postalCode)};}"
          + "function types(v){var t=v&&v['@type'];if(Array.isArray(t))return t.map(clean);"
          + "return t?[clean(t)]:[];}"
          + "function isStore(v){var t=types(v).join(' ').toLowerCase();"
          + "return t.indexOf('store')>=0||t.indexOf('place')>=0||t.indexOf('business')>=0;"
          + "}"
          + "function walk(v){if(!v||found)return;if(Array.isArray(v)){v.forEach(walk);return;}"
          + "if(typeof v!=='object')return;if(isStore(v)&&v.name){"
          + "var a=address(v.address);found={name:clean(v.name),street:a.street||'',"
          + "city:a.city||'',state:a.state||'',postal:a.postal||''};return;}"
          + "Object.keys(v).forEach(function(k){if(k!=='@graph')walk(v[k])});}"
          + "var found=null;"
          + "document.querySelectorAll('script[type=\"application/ld+json\"]').forEach(function(s){"
          + "if(found||!s.textContent)return;try{walk(JSON.parse(s.textContent))}catch(e){}});"
          + "var h1=document.querySelector('h1');"
          + "var name=found?found.name:clean(meta('og:title')||(h1?h1.innerText:''));"
          + "if(!name){var t=clean(document.title);name=t.replace(/\\s*[-|]\\s*(Walmart|Smiths).*$/i,'');}"
          + "var body=document.body?clean(document.body.innerText).substring(0,2000):'';"
          + "return JSON.stringify({name:name,addressLine:found?found.street:'',"
          + "city:found?found.city:'',state:found?found.state:'',"
          + "postalCode:found?found.postal:'',title:clean(document.title),bodyText:body});"
          + "})()";

  private BranchPageScript() {}
}
