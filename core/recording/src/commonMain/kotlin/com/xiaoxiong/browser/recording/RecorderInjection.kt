package com.xiaoxiong.browser.recording

/**
 * 录制时注入 WebView 的 JS 源码。
 * 策略：
 * 1) 在捕获阶段监听 click、submit、input、change。
 * 2) 对每个目标元素，生成稳定的定位器元数据。
 * 3) 包装 fetch / XMLHttpRequest，采集请求体（但过滤敏感 header）。
 * 4) 通过 window.XB_RECORDER.push(payload) 把事件丢给宿主。
 */
object RecorderInjection {

    /** 主注入脚本，返回原始 JS 字符串。 */
    fun main(): String = """
(function () {
  if (window.__XB_RECORDER_INSTALLED__) return;
  window.__XB_RECORDER_INSTALLED__ = true;

  function norm(s) { return (s || '').replace(/\s+/g, ' ').trim(); }
  function rowText(target) {
    var cur = target;
    while (cur && cur.parentNode && cur.nodeType === 1) {
      var tag = cur.tagName;
      if (tag === 'P' || tag === 'DIV' || tag === 'LI' || tag === 'TD') {
        return norm(cur.innerText);
      }
      cur = cur.parentNode;
    }
    return norm(document.body ? document.body.innerText : '');
  }
  function siblingLinks(target, dir) {
    var parent = target && target.parentNode;
    if (!parent) return [null, null];
    var prev = null, next = null;
    var seen = false;
    for (var i = 0; i < parent.children.length; i++) {
      var c = parent.children[i];
      if (c === target) { seen = true; continue; }
      if (c && c.tagName === 'A') {
        if (!seen && !prev) prev = norm(c.innerText || c.textContent);
        if (seen && !next) { next = norm(c.innerText || c.textContent); break; }
      }
    }
    return [prev, next];
  }
  function dupIndex(anchor) {
    var text = norm(anchor.innerText || anchor.textContent);
    var idx = 0;
    var siblings = anchor.parentNode ? anchor.parentNode.children : [];
    for (var i = 0; i < siblings.length; i++) {
      var c = siblings[i];
      if (c === anchor) break;
      if (c && c.tagName === 'A' && norm(c.innerText || c.textContent) === text) idx++;
    }
    return idx;
  }
  function pageAnchorIndex(anchor) {
    var all = document.querySelectorAll('a');
    for (var i = 0; i < all.length; i++) if (all[i] === anchor) return i;
    return -1;
  }
  function snapshotAnchor(anchor) {
    var siblings = siblingLinks(anchor, 'next');
    return {
      type: 'click',
      tag: 'a',
      text: norm(anchor.innerText || anchor.textContent),
      href: anchor.getAttribute('href'),
      rowText: rowText(anchor),
      duplicateIndex: dupIndex(anchor),
      prevText: siblings[0],
      nextText: siblings[1],
      pageAnchorIndex: pageAnchorIndex(anchor),
      target: anchor.getAttribute('target') || '_self',
    };
  }
  function snapshotInput(input) {
    var form = input.form;
    return {
      type: 'input',
      fieldName: input.getAttribute('name'),
      fieldType: input.getAttribute('type') || 'text',
      fieldKey: input.getAttribute('name') || ('#idx' + indexInForm(input)),
      placeholder: input.getAttribute('placeholder') || '',
      formAction: form ? form.getAttribute('action') : '',
      formMethod: form ? (form.getAttribute('method') || 'get').toUpperCase() : '',
      formIndex: form ? indexInForms(form) : -1,
      label: norm(input.closest('label') ? input.closest('label').innerText : ''),
    };
  }
  function snapshotFormSubmit(evt) {
    var form = evt.target;
    if (!form || form.tagName !== 'FORM') return null;
    var fd = new FormData(form);
    var fields = {};
    for (var entry of fd.entries()) {
      if (!fields[entry[0]]) fields[entry[0]] = [];
      fields[entry[0]].push(String(entry[1]));
    }
    // 尝试识别触发 submit 的按钮
    var activeBtn = document.activeElement && document.activeElement.getAttribute ? document.activeElement : null;
    var submitKey = null;
    if (activeBtn && (activeBtn.type === 'submit' || activeBtn.tagName === 'BUTTON')) {
      submitKey = activeBtn.getAttribute('name');
    }
    return {
      type: 'submit',
      formName: form.getAttribute('name'),
      formAction: form.getAttribute('action'),
      formMethod: (form.getAttribute('method') || 'get').toUpperCase(),
      formIndex: indexInForms(form),
      submitKey: submitKey,
      submitLabel: activeBtn ? norm(activeBtn.innerText || activeBtn.getAttribute('value')) : '',
      fields: fields,
    };
  }
  function indexInForm(ctrl) {
    var form = ctrl.form; if (!form) return -1;
    var els = form.elements;
    for (var i = 0; i < els.length; i++) if (els[i] === ctrl) return i;
    return -1;
  }
  function indexInForms(form) {
    var forms = document.forms;
    for (var i = 0; i < forms.length; i++) if (forms[i] === form) return i;
    return -1;
  }

  window.XB_RECORDER = {
    push: function (payload) {
      try { console.log('XB_RECORDER_PAYLOAD::' + JSON.stringify(payload)); } catch (e) {}
      if (window._XB_HOST_ON_PAYLOAD) window._XB_HOST_ON_PAYLOAD(payload);
    }
  };

  document.addEventListener('click', function (evt) {
    var t = evt.target;
    while (t && t !== document) {
      if (t.tagName === 'A') {
        var payload = snapshotAnchor(t);
        window.XB_RECORDER.push(payload);
        return;
      }
      t = t.parentNode;
    }
  }, true);

  document.addEventListener('input', function (evt) {
    var el = evt.target;
    if (!el) return;
    if (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.tagName === 'SELECT') {
      window.XB_RECORDER.push(snapshotInput(el));
    }
  }, true);

  document.addEventListener('submit', function (evt) {
    var info = snapshotFormSubmit(evt);
    if (info) window.XB_RECORDER.push(info);
  }, true);

  // 包装 fetch / XHR
  var origFetch = window.fetch;
  if (origFetch) {
    window.fetch = function (input, init) {
      try {
        var url = typeof input === 'string' ? input : (input && input.url) || '';
        var method = (init && init.method) || 'GET';
        var bodyObj = init && init.body;
        window.XB_RECORDER.push({ type: 'fetch', method: method, url: url, body: safeBody(bodyObj) });
      } catch (e) {}
      return origFetch.apply(this, arguments);
    };
  }
  var XHR = window.XMLHttpRequest;
  if (XHR && !XHR.prototype.__xb_patched__) {
    XHR.prototype.__xb_patched__ = true;
    var origOpen = XHR.prototype.open;
    XHR.prototype._xb_method = null;
    XHR.prototype._xb_url = null;
    XHR.prototype.open = function (m, u) { this._xb_method = m; this._xb_url = u; return origOpen.apply(this, arguments); };
    var origSend = XHR.prototype.send;
    XHR.prototype.send = function (body) {
      try {
        window.XB_RECORDER.push({
          type: 'xhr', method: this._xb_method, url: this._xb_url, body: safeBody(body)
        });
      } catch (e) {}
      return origSend.apply(this, arguments);
    };
  }
  function safeBody(b) {
    if (!b) return null;
    if (typeof b === 'string') return b;
    if (b instanceof FormData) {
      var out = {};
      for (var e of b.entries()) {
        if (!out[e[0]]) out[e[0]] = [];
        out[e[0]].push(String(e[1]));
      }
      return out;
    }
    try { return String(b); } catch (e) { return null; }
  }

  // 导航事件
  window.addEventListener('beforeunload', function () {
    window.XB_RECORDER.push({ type: 'navigating', url: location.href });
  });
  window.addEventListener('load', function () {
    window.XB_RECORDER.push({ type: 'page_loaded', url: location.href, title: document.title });
  });
})();
"""
}
