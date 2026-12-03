'use strict';

/* auth.js - login and register screens, session handling, logout */

async function saveSession(res) {
  state.token = res.token; state.user = res.user;
  localStorage.setItem('aiq_token', res.token);
  localStorage.setItem('aiq_user', JSON.stringify(res.user));
  await boot();
}

function logout(expired) {
  if (state.token) fetch('/api/auth/logout', { method: 'POST', headers: { Authorization: 'Bearer ' + state.token } }).catch(() => {});
  localStorage.removeItem('aiq_token'); localStorage.removeItem('aiq_user');
  state.token = null; state.user = null; state.attempt = null; state.ctx = {};
  stopTimer();
  renderAuth();
  if (expired) toast('Session expired. Please log in again.', 'err');
}

function renderAuth(mode = 'login') {
  $('#shell').innerHTML = '';
  const login = `<form data-form="login" class="stack">
      <label>Email<input name="email" type="email" required></label>
      <label>Password<input name="password" type="password" required></label>
      <button class="btn primary">Log in</button>
      <p class="hint">Demo accounts:
        <a href="#" data-act="demo" data-email="teacher@assessiq.com" data-pw="teacher123">teacher</a> |
        <a href="#" data-act="demo" data-email="student@assessiq.com" data-pw="student123">student</a></p>
    </form>`;
  const register = `<form data-form="register" class="stack">
      <label>Full name<input name="fullName" required></label>
      <label>Email<input name="email" type="email" required></label>
      <label>Password (min 6 characters)<input name="password" type="password" minlength="6" required></label>
      <label>I am a<select name="role"><option value="STUDENT">Student</option><option value="TEACHER">Teacher</option></select></label>
      <button class="btn primary">Create account</button>
    </form>`;
  render(`<div class="auth card"><div class="brand big"><span class="logo">IQ</span> AssessIQ</div>
    <p class="muted" style="text-align:center">A smart assessment and progress analytics platform</p>
    <div class="tabs">
      <button class="tab ${mode === 'login' ? 'on' : ''}" data-act="auth-mode" data-mode="login">Log in</button>
      <button class="tab ${mode === 'register' ? 'on' : ''}" data-act="auth-mode" data-mode="register">Register</button>
    </div>${mode === 'login' ? login : register}</div>`);
}

ACTIONS.go = (el) => go(el.dataset.view);
ACTIONS.logout = () => logout(false);
ACTIONS['auth-mode'] = (el) => renderAuth(el.dataset.mode);
ACTIONS.demo = (el) => {
  const f = $('form[data-form="login"]');
  f.elements.email.value = el.dataset.email;
  f.elements.password.value = el.dataset.pw;
};
FORMS.login = async (f) => saveSession(await api('/auth/login', { method: 'POST', body: formData(f) }));
FORMS.register = async (f) => {
  const body = formData(f);
  await api('/auth/register', { method: 'POST', body });
  toast('Account created');
  await saveSession(await api('/auth/login', { method: 'POST', body: { email: body.email, password: body.password } }));
};
