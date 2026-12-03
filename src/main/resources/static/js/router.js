'use strict';

/* router.js - navigation, page registry (VIEWS/ACTIONS/FORMS/CHANGES), page switching, start-up */

const NAV = {
  TEACHER: [['t-classes', 'Classes'], ['t-quizzes', 'Quizzes'], ['t-bank', 'Question bank'], ['t-reports', 'Reports']],
  STUDENT: [['s-quizzes', 'My quizzes'], ['s-results', 'My results']],
};
const NAV_OF = { 't-roster': 't-classes', 't-questions': 't-quizzes', 's-take': 's-quizzes', 's-review': 's-results' };
const VIEWS = {};
const ACTIONS = {};
const FORMS = {};
const CHANGES = {};

function renderShell() {
  const nav = NAV[state.user.role].map(([v, label]) => `<button class="nav" data-act="go" data-view="${v}">${label}</button>`).join('');
  $('#shell').innerHTML = `<header class="top"><div class="brand"><span class="logo">IQ</span> AssessIQ</div>
    <nav>${nav}</nav>
    <div class="who"><span>${esc(state.user.fullName)} <em>${esc(state.user.role.toLowerCase())}</em></span>
    <button class="btn small" data-act="logout">Log out</button></div></header>`;
}

function stopTimer() { if (state.timer) { clearInterval(state.timer); state.timer = null; } }

function go(view, ctx) {
  stopTimer();
  if (ctx) Object.assign(state.ctx, ctx);
  state.view = view;
  document.querySelectorAll('.nav').forEach((b) => b.classList.toggle('on', b.dataset.view === (NAV_OF[view] || view)));
  return Promise.resolve().then(() => VIEWS[view]()).catch((e) => {
    toast(e.message || 'Could not load this page', 'err');
    render(empty('Could not load this page.'));
  });
}
const refresh = () => go(state.view);

async function boot() {
  if (!state.token || !state.user) return renderAuth();
  try {
    await api(state.user.role === 'TEACHER' ? '/users/me' : '/student/me');
  } catch (e) {
    return renderAuth();
  }
  renderShell();
  return go(state.user.role === 'TEACHER' ? 't-classes' : 's-quizzes');
}
