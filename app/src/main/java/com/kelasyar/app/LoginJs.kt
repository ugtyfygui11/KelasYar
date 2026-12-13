package com.kelasyar.app

import org.json.JSONObject

/** JavaScript run inside the class page. Returns "login" (login form visible, one attempt made),
 *  "none" (no login form), "loading" or "error". */
object LoginJs {
    private const val BODY = """
(function (nid, idSel, btnSel) {
  try {
    if (document.readyState !== 'complete' || !document.body) return 'loading';
    function vis(e) { return !!e && (e.offsetWidth > 0 || e.offsetHeight > 0 || e.getClientRects().length > 0); }
    var field = null;
    if (idSel) { try { field = document.querySelector(idSel); } catch (e) {} }
    if (!field) {
      var list = [].slice.call(document.querySelectorAll('input')).filter(function (i) {
        var t = (i.type || 'text').toLowerCase();
        return vis(i) && (t === 'text' || t === 'tel' || t === 'number' || t === 'search' || t === '');
      });
      var re = /کد\s*ملی|ملی|national|nid|melli|codemeli|username|user/i;
      field = list.filter(function (i) {
        return re.test((i.name || '') + ' ' + (i.id || '') + ' ' + (i.placeholder || '') + ' ' + (i.getAttribute('aria-label') || ''));
      })[0] || list[0] || null;
    }
    if (!field || !vis(field)) return 'none';
    if (!field.value) {
      var setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
      field.focus();
      setter.call(field, nid);
      field.dispatchEvent(new Event('input', { bubbles: true }));
      field.dispatchEvent(new Event('change', { bubbles: true }));
    }
    var btn = null;
    if (btnSel) { try { btn = document.querySelector(btnSel); } catch (e) {} }
    if (!btn) {
      var scope = field.form || document;
      var bs = [].slice.call(scope.querySelectorAll('button,input[type=submit],input[type=button],a,[role=button]')).filter(vis);
      btn = bs.filter(function (b) { return /ورود|login|log in|sign in|submit|تایید|ثبت/i.test((b.innerText || b.value || '')); })[0] || bs[0] || null;
    }
    if (btn) { btn.click(); }
    else if (field.form) { if (field.form.requestSubmit) field.form.requestSubmit(); else field.form.submit(); }
    return 'login';
  } catch (e) { return 'error'; }
})
"""

    fun script(nid: String, idSel: String, btnSel: String): String =
        BODY.trim() + "(" + JSONObject.quote(nid) + "," + JSONObject.quote(idSel) + "," + JSONObject.quote(btnSel) + ")"
}
