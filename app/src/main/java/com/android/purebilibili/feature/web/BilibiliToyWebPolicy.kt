package com.android.purebilibili.feature.web

import com.android.purebilibili.core.util.isBilibiliWebHost
import java.net.URI

internal const val BILIBILI_APP_UA_MARKER = "BiliApp/9.25.0"

internal fun isBilibiliToyPageUrl(url: String): Boolean {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    if (!isBilibiliWebHost(uri.host)) return false
    val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }.map { it.lowercase() }
    return segments.firstOrNull() in setOf("toy", "btoy") ||
        (segments.firstOrNull() == "h5" && segments.getOrNull(1) in setOf("toy", "btoy"))
}

internal fun resolveBilibiliWebUserAgent(url: String, baseUserAgent: String): String =
    if (isBilibiliToyPageUrl(url)) "$baseUserAgent $BILIBILI_APP_UA_MARKER" else baseUserAgent

/**
 * Toy 页面缺少官方 biliInjectV2 桥：用最小桥接 toy.navigate，并改写 window.open 为当前 frame 导航，
 * 让 toy-host.js 的 JSB 与 RPC 两条路径都能进入同一套导航策略。
 */
internal const val BILIBILI_TOY_WEB_SHIM = """
(function() {
  var path = (location.pathname || '').toLowerCase();
  var isToy = path === '/toy' || path.indexOf('/toy/') === 0 ||
    path === '/btoy' || path.indexOf('/btoy/') === 0 ||
    path === '/h5/toy' || path.indexOf('/h5/toy/') === 0 ||
    path === '/h5/btoy' || path.indexOf('/h5/btoy/') === 0;
  if (!isToy) return;
  if (!window.biliInjectV2) {
    window.biliInjectV2 = {
      biliCallbackReceived: null,
      postMessage: function(raw) {
        var msg;
        try { msg = typeof raw === 'string' ? JSON.parse(raw) : raw; } catch (e) { return; }
        if (!msg || !msg.method) return;
        var id = msg.callbackId;
        var reply = function(payload) {
          try {
            if (window.biliInjectV2 && typeof window.biliInjectV2.biliCallbackReceived === 'function') {
              window.biliInjectV2.biliCallbackReceived(id, payload);
            }
          } catch (e) {}
        };
        if (msg.method === 'global.getAllSupport') {
          var list = (window.BiliJsBridge && window.BiliJsBridge.jsbV2ApiList) || [];
          reply({code: 0, data: {methods: list}});
          return;
        }
        if (msg.method === 'toy.navigate') {
          var d = msg.data || {};
          var target = null;
          if (d.type === 'space' && d.id) target = 'https://space.bilibili.com/' + encodeURIComponent(d.id);
          else if (d.type === 'video' && d.id) target = 'https://www.bilibili.com/video/' + encodeURIComponent(d.id);
          else if (d.type === 'live' && d.id) target = 'https://live.bilibili.com/' + encodeURIComponent(d.id);
          else if (d.type === 'opus' && d.id) target = 'https://www.bilibili.com/opus/' + encodeURIComponent(d.id);
          else if (d.type === 'toy' && d.id) target = 'https://www.bilibili.com/toy/' + encodeURIComponent(d.id) + '/index.html';
          else if (d.type === 'raw' && typeof d.id === 'string' && /^https?:\/\//i.test(d.id)) target = d.id;
          if (target) {
            reply({code: 0, data: {}});
            setTimeout(function() { window.location.href = target; }, 0);
            return;
          }
        }
        reply({code: 1001, msg: 'unsupported ' + msg.method});
      }
    };
  }
  if (window.__bilipaiToyWindowOpen) return;
  window.__bilipaiToyWindowOpen = true;
  var originalOpen = window.open;
  window.open = function(url) {
    if (typeof url === 'string' && url) {
      var target = url;
      var deepLink = target.match(/^bili(bili)?:\/\/space\/(\d+)/i);
      if (deepLink) target = 'https://space.bilibili.com/' + deepLink[2];
      if (/^https?:\/\//i.test(target)) {
        window.location.href = target;
        return window;
      }
    }
    return typeof originalOpen === 'function' ? originalOpen.apply(window, arguments) : null;
  };
})();
"""
