package com.xiaoxiong.browser.recording

/** 注入 WebView 的主脚本，采集 click/submit/input/xhr/fetch。 */
object RecorderInjection {
    fun main(): String = """
(function () {
  if (window.__XB_RECORDER_INSTALLED__) return;
  window.__XB_RECORDER_INSTALLED__ = true;
  function norm(s) { return (s || '').replace(/\s+/g, ' ').trim(); }
  function rowText(target) {
    var cur = target;
    while (cur && cur.parentNode && cur.nodeType === 1) {
      var tag = cur.tagName;
      if (tag === 'P' || tag === 'DIV' || tag === 'LI' || tag === 'TD') return norm(cur.innerText);
      cur = cur.parentNode;
    }
    return norm(document.body ? document.body.innerText : '');
  }
  function dupIndex(anchor) {
    var text = norm(anchor.innerText || anchor.textContent);
    var idx = 0; var siblings = anchor.parentNode ? anchor.parentNode.children : [];
    for (var i = 0; i < siblings.length; i++) {
      var c = siblings[i]; if (c === anchor) break;
      if (c && c.tagName === 'A' && norm(c.innerText || c.textContent) === text) idx++;
    }
    return idx;
  }
  function siblingLinks(target, dir) {
    var parent = target && target.parentNode; if (!parent) return [null, null];
    var prev = null, next = null, seen = false;
    for (var i = 0; i < parent.children.length; i++) {
      var c = parent.children[i]; if (c === target) { seen = true; continue; }
      if (c && c.tagName === 'A') {
        if (!seen && !prev) prev = norm(c.innerText || c.textContent);
        if (seen && !next) { next = norm(c.innerText || c.textContent); break; }
      }
    }
    return [prev, next];
  }
  function pageAnchorIndex(anchor) {
    var all = document.querySelectorAll('a');
    for (var i = 0; i < all.length; i++) if (all[i] === anchor) return i;
    return -1;
  }
  function snapshotAnchor(a) {
    var sib = siblingLinks(a);
    return {
      type: 'click', text: norm(a.innerText || a.textContent),
      href: a.getAttribute('href'), rowText: rowText(a),
      duplicateIndex: dupIndex(a), prevText: sib[0], nextText: sib[1],
      pageAnchorIndex: pageAnchorIndex(a), target: a.getAttribute('target') || '_self',
    };
  }
  function snapshotInput(inp) {
    var form = inp.form;
    return {
      type: 'input', fieldName: inp.getAttribute('name'),
      fieldKey: inp.getAttribute('name') || ('#idx' + indexInForm(inp)),
      fieldType: inp.getAttribute('type') || 'text', placeholder: inp.getAttribute('placeholder') || '',
      formAction: form ? form.getAttribute('action') : '',
      formMethod: form ? (form.getAttribute('method') || 'get').toUpperCase() : '',
      formIndex: form ? indexInForms(form) : -1,
    };
  }
  function snapshotFormSubmit(evt) {
    var form = evt.target; if (!form || form.tagName !== 'FORM') return null;
    var fd = new FormData(form); var fields = {};
    for (var e of fd.entries()) { if (!fields[e[0]]) fields[e[0]] = []; fields[e[0]].push(String(e[1])); }
    return {
      type: 'submit', formName: form.getAttribute('name'),
      formAction: form.getAttribute('action'),
      formMethod: (form.getAttribute('method') || 'get').toUpperCase(),
      formIndex: indexInForms(form),
      fields: fields,
    };
  }
  function indexInForm(ctrl) { var form = ctrl.form; if (!form) return -1; var els = form.elements; for (var i = 0; i < els.length; i++) if (els[i] === ctrl) return i; return -1; }
  function indexInForms(form) { var forms = document.forms; for (var i = 0; i < forms.length; i++) if (forms[i] === form) return i; return -1; }

  window.XB_RECORDER = {
    push: function (p) {
      try { console.log('XB_RECORDER_PAYLOAD::' + JSON.stringify(p)); } catch (e) {}
      if (window._XB_HOST_ON_PAYLOAD) window._XB_HOST_ON_PAYLOAD(p);
    }
  };

  document.addEventListener('click', function (evt) {
    var t = evt.target;
    while (t && t !== document) { if (t.tagName === 'A') { window.XB_RECORDER.push(snapshotAnchor(t)); return; } t = t.parentNode; }
  }, true);
  document.addEventListener('input', function (evt) {
    var el = evt.target; if (!el) return;
    if (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.tagName === 'SELECT') window.XB_RECORDER.push(snapshotInput(el));
  }, true);
  document.addEventListener('submit', function (evt) {
    var info = snapshotFormSubmit(evt); if (info) window.XB_RECORDER.push(info);
  }, true);

  var origFetch = window.fetch;
  if (origFetch) {
    window.fetch = function (input, init) {
      try {
        var url = typeof input === 'string' ? input : (input && input.url) || '';
        window.XB_RECORDER.push({ type: 'fetch', method: (init && init.method) || 'GET', url: url });
      } catch (e) {}
      return origFetch.apply(this, arguments);
    };
  }
  var XHR = window.XMLHttpRequest;
  if (XHR && !XHR.prototype.__xb_patched__) {
    XHR.prototype.__xb_patched__ = true;
    var origOpen = XHR.prototype.open; var origSend = XHR.prototype.send;
    XHR.prototype._xb_method = null; XHR.prototype._xb_url = null;
    XHR.prototype.open = function (m, u) { this._xb_method = m; this._xb_url = u; return origOpen.apply(this, arguments); };
    XHR.prototype.send = function (body) {
      try { window.XB_RECORDER.push({ type: 'xhr', method: this._xb_method, url: this._xb_url }); } catch (e) {}
      return origSend.apply(this, arguments);
    };
  }

  window.addEventListener('load', function () { window.XB_RECORDER.push({ type: 'page_loaded', url: location.href, title: document.title }); });
})();
"""
}
