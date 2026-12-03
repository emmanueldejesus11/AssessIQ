'use strict';

/* main.js - click/submit/change handlers and application start */

document.addEventListener('click', (e) => {
  const el = e.target.closest('[data-act]');
  const fn = el && ACTIONS[el.dataset.act];
  if (!fn) return;
  e.preventDefault();
  guard(() => fn(el));
});
document.addEventListener('submit', (e) => {
  const f = e.target.closest('form[data-form]');
  const fn = f && FORMS[f.dataset.form];
  if (!fn) return;
  e.preventDefault();
  guard(() => fn(f));
});
document.addEventListener('change', (e) => {
  const el = e.target.closest('[data-change]');
  const fn = el && CHANGES[el.dataset.change];
  if (fn) guard(() => fn(el));
});

boot();
