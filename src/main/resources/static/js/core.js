'use strict';

/* core.js - shared state, small helpers, toast messages, API and CSV download helpers */

const state = {
  token: localStorage.getItem('aiq_token'),
  user: JSON.parse(localStorage.getItem('aiq_user') || 'null'),
  view: null,
  ctx: {},        // remembers selections (class, quiz, report, ...)
  attempt: null,  // quiz the student is taking right now
  timer: null,
};

const $ = (sel, root = document) => root.querySelector(sel);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmtDate = (s) => (s ? String(s).replace('T', ' ').slice(0, 16) : '-');
const formData = (f) => Object.fromEntries(new FormData(f).entries());
const TYPE = { MULTIPLE_CHOICE: 'Multiple choice', TRUE_FALSE: 'True / False', SHORT_ANSWER: 'Short answer' };
const render = (html) => { $('#app').innerHTML = html; };
const empty = (msg) => `<div class="card"><p class="muted">${esc(msg)}</p></div>`;
const badge = (text, kind = '') => `<span class="badge ${kind}">${esc(text)}</span>`;
const stat = (label, value) => `<div class="stat"><b>${esc(value)}</b><span>${esc(label)}</span></div>`;
const bar = (label, pct, note = '') =>
  `<div class="bar"><div class="bar-top"><span>${esc(label)}${note ? ' <span class="muted">' + esc(note) + '</span>' : ''}</span><span>${pct}%</span></div>` +
  `<div class="track"><div class="fill ${pct < 70 ? 'low' : ''}" style="width:${Math.min(100, pct)}%"></div></div></div>`;

function toast(msg, type = 'ok') {
  const el = document.createElement('div');
  el.className = 'toast ' + (type === 'err' ? 'err' : '');
  el.textContent = msg;
  $('#toasts').appendChild(el);
  setTimeout(() => el.remove(), 4000);
}

async function guard(fn) {
  try { return await fn(); } catch (e) { toast(e.message || 'Something went wrong', 'err'); }
}

async function api(path, opts = {}) {
  const headers = {};
  if (state.token) headers.Authorization = 'Bearer ' + state.token;
  if (opts.body) headers['Content-Type'] = 'application/json';
  const res = await fetch('/api' + path, {
    method: opts.method || 'GET',
    headers,
    body: opts.body ? JSON.stringify(opts.body) : undefined,
  });
  if (res.status === 401 && state.token) {
    logout(true);
    throw new Error('Session expired. Please log in again.');
  }
  if (res.status === 204) return null;
  const isJson = (res.headers.get('content-type') || '').includes('json');
  const data = isJson ? await res.json() : await res.text();
  if (!res.ok) throw new Error((data && data.message) || 'Request failed (' + res.status + ')');
  return data;
}

async function downloadCsv(path, filename) {
  const res = await fetch('/api' + path, { headers: { Authorization: 'Bearer ' + state.token } });
  if (!res.ok) {
    let msg = 'Export failed';
    try { msg = (await res.json()).message || msg; } catch (e) { /* not json */ }
    throw new Error(msg);
  }
  const url = URL.createObjectURL(await res.blob());
  const a = document.createElement('a');
  a.href = url; a.download = filename;
  document.body.appendChild(a); a.click(); a.remove();
  URL.revokeObjectURL(url);
}
