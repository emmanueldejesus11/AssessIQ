'use strict';

/* =====================================================================
   AssessIQ UI - plain JavaScript, no build step.
   Served by Spring Boot from /static, so it calls the API on the same origin (/api/...).
   ===================================================================== */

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

/* ---------------------------------------------------------------- auth */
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

/* ---------------------------------------------------------- navigation */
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

/* ------------------------------------------------------ teacher: classes */
VIEWS['t-classes'] = async () => {
  const classes = await api('/classes/mine');
  render(`<div class="head"><div><h2>My classes</h2><span class="muted">Students join with the section code, or you can add them by email.</span></div></div>
    <div class="grid two">
      <section class="card"><h3>Create a class</h3>
        <form data-form="class-create" class="stack">
          <label>Class name<input name="name" required placeholder="Intro to Programming"></label>
          <label>Section / join code<input name="sectionCode" required placeholder="IP-G2"></label>
          <button class="btn primary">Create class</button>
        </form></section>
      <section class="card"><h3>Your classes</h3>${classes.length ? classes.map((c) => `
        <div class="row item"><div><strong>${esc(c.name)}</strong><div class="muted">Join code: <code>${esc(c.sectionCode)}</code></div></div>
          <div class="actions">
            <button class="btn small" data-act="roster" data-id="${c.id}">Students</button>
            <button class="btn small" data-act="quizzes-of" data-id="${c.id}">Quizzes</button>
            <button class="btn small" data-act="report-class" data-id="${c.id}">Report</button>
            <button class="btn small" data-act="export-class" data-id="${c.id}">CSV</button>
            <button class="btn small danger" data-act="del-class" data-id="${c.id}">Delete</button>
          </div></div>`).join('') : '<p class="muted">No classes yet.</p>'}</section>
    </div>`);
};
FORMS['class-create'] = async (f) => {
  await api('/classes', { method: 'POST', body: formData(f) });
  toast('Class created'); refresh();
};
ACTIONS.roster = (el) => go('t-roster', { classId: Number(el.dataset.id) });
ACTIONS['quizzes-of'] = (el) => go('t-quizzes', { classId: Number(el.dataset.id), editQuizId: null });
ACTIONS['report-class'] = (el) => go('t-reports', { report: 'class:' + el.dataset.id });
ACTIONS['export-class'] = (el) => downloadCsv(`/export/classes/${el.dataset.id}/results.csv`, `class-${el.dataset.id}-results.csv`);
ACTIONS['del-class'] = async (el) => {
  if (!confirm('Delete this class?')) return;
  await api('/classes/' + el.dataset.id, { method: 'DELETE' });
  toast('Class deleted'); refresh();
};

VIEWS['t-roster'] = async () => {
  const id = state.ctx.classId;
  const [cls, students] = await Promise.all([api('/classes/' + id), api(`/classes/${id}/students`)]);
  render(`<div class="head"><div><h2>${esc(cls.name)}: students</h2><span class="muted">Join code: <code>${esc(cls.sectionCode)}</code></span></div>
      <button class="btn" data-act="go" data-view="t-classes">Back to classes</button></div>
    <div class="grid two">
      <section class="card"><h3>Add a student by email</h3>
        <form data-form="roster-add" class="stack"><label>Student email<input name="email" type="email" required placeholder="student@assessiq.com"></label>
        <button class="btn primary">Add to class</button></form></section>
      <section class="card"><h3>Enrolled (${students.length})</h3>${students.length ? students.map((s) => `
        <div class="row item"><div><strong>${esc(s.fullName)}</strong><div class="muted">${esc(s.email)}</div></div>
        <button class="btn small danger" data-act="roster-remove" data-id="${s.id}">Remove</button></div>`).join('') : '<p class="muted">No students yet.</p>'}</section>
    </div>`);
};
FORMS['roster-add'] = async (f) => {
  await api(`/classes/${state.ctx.classId}/students`, { method: 'POST', body: { email: f.elements.email.value } });
  toast('Student added'); refresh();
};
ACTIONS['roster-remove'] = async (el) => {
  await api(`/classes/${state.ctx.classId}/students/${el.dataset.id}`, { method: 'DELETE' });
  toast('Student removed'); refresh();
};

/* ------------------------------------------------------ teacher: quizzes */
VIEWS['t-quizzes'] = async () => {
  const classes = await api('/classes/mine');
  if (!classes.length) { render(empty('Create a class first, then add quizzes to it.')); return; }
  let cid = state.ctx.classId;
  if (!classes.some((c) => c.id === cid)) cid = classes[0].id;
  state.ctx.classId = cid;
  const quizzes = await api('/quizzes/by-class/' + cid);
  const edit = quizzes.find((q) => q.id === state.ctx.editQuizId) || null;
  render(`<div class="head"><div><h2>Quizzes</h2></div>
      <label style="min-width:240px">Class<select data-change="pick-class">${classes.map((c) => `<option value="${c.id}" ${c.id === cid ? 'selected' : ''}>${esc(c.name)} (${esc(c.sectionCode)})</option>`).join('')}</select></label></div>
    <section class="card"><h3>${edit ? 'Edit quiz' : 'Create a quiz'}</h3>
      <form data-form="quiz-save" class="stack">
        <input type="hidden" name="id" value="${edit ? edit.id : ''}">
        <input type="hidden" name="closeAt" value="${edit && edit.closeAt ? esc(edit.closeAt) : ''}">
        <div class="grid two">
          <label>Title<input name="title" required value="${edit ? esc(edit.title) : ''}" placeholder="Week 1 Quiz"></label>
          <label>Time limit in minutes (0 = no limit)<input name="timeLimitMinutes" type="number" min="0" required value="${edit ? edit.timeLimitMinutes : 15}"></label>
        </div>
        <label class="check"><input type="checkbox" name="randomizeOrder" ${!edit || edit.randomizeOrder ? 'checked' : ''}> Randomize question and answer order</label>
        <label class="check"><input type="checkbox" name="published" ${edit && edit.published ? 'checked' : ''}> Published (students can see it)</label>
        <div class="actions"><button class="btn primary">${edit ? 'Save changes' : 'Create quiz'}</button>
          ${edit ? '<button type="button" class="btn" data-act="quiz-edit-cancel">Cancel</button>' : ''}</div>
      </form></section>
    <section class="card"><h3>Quizzes in this class</h3>${quizzes.length ? quizzes.map((q) => `
      <div class="row item"><div><strong>${esc(q.title)}</strong>
        <div>${q.published ? badge('Published', 'green') : badge('Draft', 'amber')}${q.closed ? badge('Closed', 'red') : badge('Open', 'blue')}
        ${badge(q.timeLimitMinutes ? q.timeLimitMinutes + ' min' : 'No time limit')}${q.randomizeOrder ? badge('Shuffled') : ''}</div></div>
        <div class="actions">
          <button class="btn small" data-act="quiz-questions" data-id="${q.id}">Questions</button>
          <button class="btn small" data-act="quiz-edit" data-id="${q.id}">Edit</button>
          <button class="btn small" data-act="quiz-publish" data-id="${q.id}">${q.published ? 'Unpublish' : 'Publish'}</button>
          <button class="btn small" data-act="${q.closed ? 'quiz-reopen' : 'quiz-close'}" data-id="${q.id}">${q.closed ? 'Reopen' : 'Close quiz'}</button>
          <button class="btn small" data-act="quiz-report" data-id="${q.id}">Report</button>
          <button class="btn small" data-act="quiz-csv" data-id="${q.id}">CSV</button>
          <button class="btn small danger" data-act="quiz-delete" data-id="${q.id}">Delete</button>
        </div></div>`).join('') : '<p class="muted">No quizzes yet.</p>'}</section>`);
};
CHANGES['pick-class'] = (el) => { state.ctx.classId = Number(el.value); state.ctx.editQuizId = null; return refresh(); };
FORMS['quiz-save'] = async (f) => {
  const body = {
    title: f.elements.title.value.trim(),
    timeLimitMinutes: Number(f.elements.timeLimitMinutes.value),
    randomizeOrder: f.elements.randomizeOrder.checked,
    published: f.elements.published.checked,
  };
  const id = f.elements.id.value;
  if (id) {
    body.closeAt = f.elements.closeAt.value || null;
    await api('/quizzes/' + id, { method: 'PUT', body });
    toast('Quiz updated');
  } else {
    body.schoolClass = { id: state.ctx.classId };
    await api('/quizzes', { method: 'POST', body });
    toast('Quiz created');
  }
  state.ctx.editQuizId = null; refresh();
};
ACTIONS['quiz-edit'] = (el) => { state.ctx.editQuizId = Number(el.dataset.id); return refresh(); };
ACTIONS['quiz-edit-cancel'] = () => { state.ctx.editQuizId = null; return refresh(); };
ACTIONS['quiz-questions'] = (el) => go('t-questions', { quizId: Number(el.dataset.id) });
ACTIONS['quiz-publish'] = async (el) => {
  const q = await api('/quizzes/' + el.dataset.id);
  await api('/quizzes/' + q.id, { method: 'PUT', body: { title: q.title, timeLimitMinutes: q.timeLimitMinutes, randomizeOrder: q.randomizeOrder, published: !q.published, closeAt: q.closeAt } });
  toast(q.published ? 'Quiz unpublished' : 'Quiz published'); refresh();
};
ACTIONS['quiz-close'] = async (el) => {
  if (!confirm('Close this quiz? Students will no longer be able to start it and can review their answers.')) return;
  await api(`/quizzes/${el.dataset.id}/close`, { method: 'POST' });
  toast('Quiz closed'); refresh();
};
ACTIONS['quiz-reopen'] = async (el) => { await api(`/quizzes/${el.dataset.id}/reopen`, { method: 'POST' }); toast('Quiz reopened'); refresh(); };
ACTIONS['quiz-report'] = (el) => go('t-reports', { report: 'quiz:' + el.dataset.id });
ACTIONS['quiz-csv'] = (el) => downloadCsv(`/export/quizzes/${el.dataset.id}/results.csv`, `quiz-${el.dataset.id}-results.csv`);
ACTIONS['quiz-delete'] = async (el) => {
  if (!confirm('Delete this quiz? (A quiz that already has questions or attempts cannot be deleted.)')) return;
  await api('/quizzes/' + el.dataset.id, { method: 'DELETE' });
  toast('Quiz deleted'); refresh();
};

/* ---------------------------------------------------- teacher: questions */
VIEWS['t-questions'] = async () => {
  const qid = state.ctx.quizId;
  const [quiz, questions, topics] = await Promise.all([api('/quizzes/' + qid), api('/questions/by-quiz/' + qid), api('/topics')]);
  render(`<div class="head"><div><h2>${esc(quiz.title)}: questions</h2><span class="muted">${questions.length} question(s)</span></div>
      <div class="actions"><button class="btn" data-act="go" data-view="t-bank">Add from question bank</button>
      <button class="btn" data-act="go" data-view="t-quizzes">Back to quizzes</button></div></div>
    <div class="grid two">
      <section class="card"><h3>Add a question</h3>
        <form data-form="question-add" class="stack" id="qform">
          <label>Question<textarea name="questionText" required></textarea></label>
          <div class="grid two">
            <label>Type<select name="questionType" data-change="q-type"><option value="MULTIPLE_CHOICE">Multiple choice</option><option value="TRUE_FALSE">True / False</option><option value="SHORT_ANSWER">Short answer</option></select></label>
            <label>Points<input name="points" type="number" min="1" value="1" required></label>
          </div>
          <div class="grid two">
            <label>Topic<select name="topicId"><option value="">No topic</option>${topics.map((t) => `<option value="${t.id}">${esc(t.name)}</option>`).join('')}</select></label>
            <label>...or new topic<input name="newTopic" placeholder="e.g. Databases"></label>
          </div>
          <div id="opt-mc" class="stack"><span class="muted">Fill in the options and select the correct one.</span>
            ${[0, 1, 2, 3].map((i) => `<label class="check"><input type="radio" name="correctMc" value="${i}" ${i === 0 ? 'checked' : ''}><input name="mc${i}" placeholder="Option ${i + 1}"></label>`).join('')}</div>
          <div id="opt-tf" class="stack hidden"><span class="muted">Select the correct answer.</span>
            <label class="check"><input type="radio" name="correctTf" value="True" checked> True</label>
            <label class="check"><input type="radio" name="correctTf" value="False"> False</label></div>
          <div id="opt-sa" class="hidden"><label>Accepted answers (one per line; matching ignores capitals)<textarea name="sa"></textarea></label></div>
          <button class="btn primary">Add question</button>
        </form></section>
      <section class="card"><h3>Questions in this quiz</h3>${questions.length ? questions.map((q, i) => `
        <div class="row item" style="align-items:flex-start"><div><strong>${i + 1}. ${esc(q.questionText)}</strong>
          <div>${badge(TYPE[q.questionType])}${badge(q.points + ' pt')}${q.topic ? badge(q.topic.name, 'blue') : ''}</div>
          <ul class="choices">${q.choices.map((c) => `<li class="${c.correct ? 'right' : ''}">${esc(c.choiceText)}${c.correct ? ' (correct)' : ''}</li>`).join('')}</ul></div>
          <button class="btn small danger" data-act="question-delete" data-id="${q.id}">Delete</button></div>`).join('') : '<p class="muted">No questions yet.</p>'}</section>
    </div>`);
};
CHANGES['q-type'] = (el) => {
  const t = el.value;
  $('#opt-mc').classList.toggle('hidden', t !== 'MULTIPLE_CHOICE');
  $('#opt-tf').classList.toggle('hidden', t !== 'TRUE_FALSE');
  $('#opt-sa').classList.toggle('hidden', t !== 'SHORT_ANSWER');
};
FORMS['question-add'] = async (f) => {
  const type = f.elements.questionType.value;
  let choices = [];
  if (type === 'MULTIPLE_CHOICE') {
    const correct = f.elements.correctMc.value;
    for (let i = 0; i < 4; i++) {
      const text = f.elements['mc' + i].value.trim();
      if (text) choices.push({ choiceText: text, correct: String(i) === correct });
    }
    if (choices.length < 2) throw new Error('Add at least two options');
    if (!choices.some((c) => c.correct)) throw new Error('Select the correct option (and fill in its text)');
  } else if (type === 'TRUE_FALSE') {
    const v = f.elements.correctTf.value;
    choices = [{ choiceText: 'True', correct: v === 'True' }, { choiceText: 'False', correct: v === 'False' }];
  } else {
    choices = f.elements.sa.value.split('\n').map((s) => s.trim()).filter(Boolean).map((t) => ({ choiceText: t, correct: true }));
    if (!choices.length) throw new Error('Enter at least one accepted answer');
  }
  let topicId = f.elements.topicId.value;
  const newTopic = f.elements.newTopic.value.trim();
  if (newTopic) {
    const existing = (await api('/topics')).find((t) => t.name.toLowerCase() === newTopic.toLowerCase());
    topicId = existing ? existing.id : (await api('/topics', { method: 'POST', body: { name: newTopic } })).id;
  }
  await api('/questions', {
    method: 'POST',
    body: {
      quiz: { id: state.ctx.quizId },
      topic: topicId ? { id: Number(topicId) } : null,
      questionText: f.elements.questionText.value.trim(),
      questionType: type,
      points: Number(f.elements.points.value),
      choices,
    },
  });
  toast('Question added'); refresh();
};
ACTIONS['question-delete'] = async (el) => {
  if (!confirm('Delete this question?')) return;
  await api('/questions/' + el.dataset.id, { method: 'DELETE' });
  toast('Question deleted'); refresh();
};

/* ------------------------------------------------- teacher: question bank */
VIEWS['t-bank'] = async () => {
  const [topics, classes] = await Promise.all([api('/topics'), api('/classes/mine')]);
  const quizzes = (await Promise.all(classes.map((c) => api('/quizzes/by-class/' + c.id)))).flat();
  const kw = state.ctx.bankKw || '';
  const tid = state.ctx.bankTopic || '';
  const params = new URLSearchParams();
  if (kw) params.set('keyword', kw);
  if (tid) params.set('topicId', tid);
  const questions = await api('/question-bank' + (params.toString() ? '?' + params : ''));
  const target = state.ctx.quizId;
  const options = quizzes.map((q) => `<option value="${q.id}" ${q.id === target ? 'selected' : ''}>${esc(q.title)} (${esc(q.schoolClass.name)})</option>`).join('');
  render(`<div class="head"><div><h2>Question bank</h2><span class="muted">Every question you wrote is reusable. Copy it into any of your quizzes.</span></div></div>
    <section class="card"><form data-form="bank-search" class="grid two">
      <label>Search text<input name="keyword" value="${esc(kw)}" placeholder="e.g. SQL"></label>
      <label>Topic<select name="topicId"><option value="">All topics</option>${topics.map((t) => `<option value="${t.id}" ${String(t.id) === String(tid) ? 'selected' : ''}>${esc(t.name)}</option>`).join('')}</select></label>
      <div><button class="btn primary">Search</button></div></form></section>
    <section class="card"><h3>${questions.length} question(s)</h3>${questions.length ? questions.map((q) => `
      <div class="row item" style="align-items:flex-start"><div><strong>${esc(q.questionText)}</strong>
        <div>${badge(TYPE[q.questionType])}${badge(q.points + ' pt')}${q.topic ? badge(q.topic.name, 'blue') : ''}<span class="muted">from ${esc(q.quiz.title)}</span></div></div>
        <div class="actions"><select id="copy-${q.id}" style="width:auto">${options}</select>
        <button class="btn small primary" data-act="bank-copy" data-id="${q.id}">Copy to quiz</button></div></div>`).join('') : '<p class="muted">Nothing found.</p>'}</section>`);
};
FORMS['bank-search'] = (f) => { state.ctx.bankKw = f.elements.keyword.value.trim(); state.ctx.bankTopic = f.elements.topicId.value; return refresh(); };
ACTIONS['bank-copy'] = async (el) => {
  const quizId = $('#copy-' + el.dataset.id).value;
  if (!quizId) throw new Error('Create a quiz first');
  await api(`/question-bank/${el.dataset.id}/copy-to/${quizId}`, { method: 'POST' });
  toast('Question copied');
};

/* --------------------------------------------------- teacher: dashboards */
VIEWS['t-reports'] = async () => {
  const classes = await api('/classes/mine');
  if (!classes.length) { render(empty('Create a class and a quiz first.')); return; }
  const quizzes = (await Promise.all(classes.map((c) => api('/quizzes/by-class/' + c.id)))).flat();
  let sel = state.ctx.report;
  const valid = sel && (sel.startsWith('class:') ? classes.some((c) => 'class:' + c.id === sel) : quizzes.some((q) => 'quiz:' + q.id === sel));
  if (!valid) sel = quizzes.length ? 'quiz:' + quizzes[0].id : 'class:' + classes[0].id;
  state.ctx.report = sel;
  const [scope, id] = sel.split(':');
  const r = await api(`/dashboard/teacher/${scope === 'class' ? 'classes' : 'quizzes'}/${id}`);
  render(`<div class="head"><div><h2>Reports</h2><span class="muted">Class average, weak topics and question difficulty.</span></div>
      <div class="actions"><label style="min-width:260px">Show results for<select data-change="report-pick">
        <optgroup label="Classes">${classes.map((c) => `<option value="class:${c.id}" ${sel === 'class:' + c.id ? 'selected' : ''}>${esc(c.name)} (all quizzes)</option>`).join('')}</optgroup>
        <optgroup label="Quizzes">${quizzes.map((q) => `<option value="quiz:${q.id}" ${sel === 'quiz:' + q.id ? 'selected' : ''}>${esc(q.title)} (${esc(q.schoolClass.name)})</option>`).join('')}</optgroup>
      </select></label><button class="btn" data-act="export-report">Download CSV</button></div></div>
    <div class="grid stats" style="margin-bottom:16px">${stat('Submitted attempts', r.totalAttempts)}${stat('Class average', r.averagePercentage + '%')}${stat('Highest', r.highestPercentage + '%')}${stat('Lowest', r.lowestPercentage + '%')}</div>
    <div class="grid two">
      <section class="card"><h3>Topic performance (weakest first)</h3>${r.topicPerformance.length
        ? r.topicPerformance.map((t) => bar(t.topic, t.percentage, `${t.earnedPoints}/${t.possiblePoints} pts`)).join('')
        : '<p class="muted">No submitted attempts yet.</p>'}</section>
      <section class="card"><h3>Question difficulty (hardest first)</h3>${r.questionDifficulty.length ? `<table><tr><th>Question</th><th>Correct</th><th></th></tr>${r.questionDifficulty.map((q) => `
        <tr><td>${esc(q.questionText)}<div class="muted">${esc(q.topic)}</div></td><td>${q.timesCorrect}/${q.timesAnswered} (${q.correctRate}%)</td><td>${q.correctRate < 50 ? badge('Hard', 'red') : badge('OK', 'green')}</td></tr>`).join('')}</table>` : '<p class="muted">No submitted attempts yet.</p>'}</section>
    </div>`);
};
CHANGES['report-pick'] = (el) => { state.ctx.report = el.value; return refresh(); };
ACTIONS['export-report'] = () => {
  const [scope, id] = state.ctx.report.split(':');
  return downloadCsv(`/export/${scope === 'class' ? 'classes' : 'quizzes'}/${id}/results.csv`, `${scope}-${id}-results.csv`);
};

/* ----------------------------------------------------- student: quizzes */
VIEWS['s-quizzes'] = async () => {
  const quizzes = await api('/student/quizzes');
  render(`<div class="head"><div><h2>My quizzes</h2><span class="muted">Published quizzes from your classes.</span></div></div>
    <div class="grid two">
      <section class="card"><h3>Join a class</h3>
        <form data-form="join-class" class="stack"><label>Section code from your teacher<input name="sectionCode" required placeholder="IP-G2"></label>
        <button class="btn primary">Join class</button></form></section>
      <section class="card"><h3>Available quizzes</h3>${quizzes.length ? quizzes.map((q) => `
        <div class="row item"><div><strong>${esc(q.title)}</strong><div class="muted">${esc(q.schoolClass.name)}</div>
          <div>${badge(q.timeLimitMinutes ? q.timeLimitMinutes + ' min' : 'No time limit')}</div></div>
          <button class="btn primary" data-act="quiz-start" data-id="${q.id}" data-limit="${q.timeLimitMinutes}">Start quiz</button></div>`).join('')
        : '<p class="muted">No quizzes available. Join a class or wait for your teacher to publish one.</p>'}</section>
    </div>`);
};
FORMS['join-class'] = async (f) => {
  await api('/student/classes/join', { method: 'POST', body: { sectionCode: f.elements.sectionCode.value } });
  toast('You joined the class'); refresh();
};
ACTIONS['quiz-start'] = async (el) => {
  const limit = Number(el.dataset.limit);
  if (!confirm(limit ? `Start now? You will have ${limit} minute(s) and the timer cannot be paused.` : 'Start this quiz now?')) return;
  state.attempt = await api(`/student/quizzes/${el.dataset.id}/start`, { method: 'POST' });
  return go('s-take');
};

/* ------------------------------------------------------ student: take quiz */
const clock = (s) => String(Math.floor(s / 60)).padStart(2, '0') + ':' + String(s % 60).padStart(2, '0');

VIEWS['s-take'] = async () => {
  const a = state.attempt;
  if (!a) { await go('s-quizzes'); return; }
  render(`<div class="timer"><span>${esc(a.quizTitle)}</span><b id="timer"></b></div>
    <form id="quiz-form" data-form="submit-attempt">${a.questions.map((q, i) => `
      <div class="card q"><div class="qhead"><span class="num">${i + 1}</span><div><p>${esc(q.questionText)}</p>
        <span class="muted">${q.points} point(s) | ${esc(TYPE[q.questionType])}</span></div></div>
        ${q.questionType === 'SHORT_ANSWER'
          ? `<input name="sa_${q.id}" placeholder="Type your answer" autocomplete="off">`
          : q.choices.map((c) => `<label class="opt"><input type="radio" name="q_${q.id}" value="${c.id}"><span>${esc(c.choiceText)}</span></label>`).join('')}
      </div>`).join('')}
      <button class="btn primary">Submit answers</button></form>`);
  startTimer(a.timeLimitMinutes * 60);
};
function startTimer(total) {
  stopTimer();
  const el = $('#timer');
  if (!total) { el.textContent = 'No time limit'; return; }
  let left = total;
  const tick = () => {
    el.textContent = clock(Math.max(left, 0));
    el.classList.toggle('warn', left <= 60);
    if (left <= 0) {
      stopTimer();
      toast('Time is up. Submitting your answers...', 'err');
      guard(() => submitAttempt());
      return;
    }
    left -= 1;
  };
  tick();
  state.timer = setInterval(tick, 1000);
}
FORMS['submit-attempt'] = () => submitAttempt();
async function submitAttempt() {
  const a = state.attempt;
  const form = $('#quiz-form');
  if (!a || !form || a.submitting) return;
  a.submitting = true;
  const answers = a.questions.map((q) => {
    if (q.questionType === 'SHORT_ANSWER') return { questionId: q.id, answerText: form.elements['sa_' + q.id].value };
    const picked = form.querySelector(`input[name="q_${q.id}"]:checked`);
    return { questionId: q.id, selectedChoiceId: picked ? Number(picked.value) : null };
  });
  try {
    const res = await api(`/student/attempts/${a.attemptId}/submit`, { method: 'POST', body: { answers } });
    stopTimer();
    showResult(res, a);
  } catch (e) {
    a.submitting = false;
    throw e;
  }
}
function showResult(res, a) {
  const s = res.summary;
  const choiceText = (qid, cid) => {
    const q = a.questions.find((x) => x.id === qid);
    const c = q && q.choices.find((x) => x.id === cid);
    return c ? c.choiceText : null;
  };
  state.attempt = null;
  render(`<section class="card score"><span class="muted">${esc(s.quizTitle)}</span><b>${s.score} / ${s.totalPoints}</b>
      <span class="muted">${s.percentage}% | your result was saved</span>
      <div class="actions" style="justify-content:center;margin-top:14px"><button class="btn primary" data-act="go" data-view="s-results">View my results</button>
      <button class="btn" data-act="go" data-view="s-quizzes">Back to quizzes</button></div></section>
    <section class="card"><h3>Answer summary</h3>${res.answers.map((x, i) => `
      <div class="row item"><div><strong>${i + 1}. ${esc(x.questionText)}</strong>
        <div class="muted">Your answer: ${esc(x.answerText || choiceText(x.questionId, x.selectedChoiceId) || '(no answer)')}</div></div>
        <span class="${x.correct ? 'ok' : 'no'}">${x.correct ? 'Correct' : 'Wrong'}</span></div>`).join('')}
      <p class="hint">The correct answers are shown in My results once your teacher closes the quiz.</p></section>`);
}

/* ---------------------------------------------------- student: my results */
VIEWS['s-results'] = async () => {
  const [dash, recs] = await Promise.all([api('/dashboard/student'), api('/dashboard/student/recommendations')]);
  render(`<div class="head"><div><h2>My results</h2><span class="muted">Score history and performance by topic.</span></div></div>
    <div class="grid stats" style="margin-bottom:16px">${stat('Quizzes taken', dash.history.length)}${stat('Average score', dash.averagePercentage + '%')}</div>
    <div class="grid two">
      <section class="card"><h3>Performance by topic (weakest first)</h3>${dash.topicPerformance.length
        ? dash.topicPerformance.map((t) => bar(t.topic, t.percentage, `${t.earnedPoints}/${t.possiblePoints} pts`)).join('')
        : '<p class="muted">Take a quiz to see your topics.</p>'}</section>
      <section class="card"><h3>Review these topics</h3>${recs.length
        ? recs.map((r) => `<div class="row item"><div>${badge(r.topic, 'red')}<div class="muted">${esc(r.suggestion)}</div></div></div>`).join('')
        : '<p class="muted">Nothing to review. Keep it up!</p>'}</section>
    </div>
    <section class="card"><h3>Score history</h3>${dash.history.length ? `<table><tr><th>Quiz</th><th>Score</th><th>Percent</th><th>Submitted</th><th></th></tr>${dash.history.map((h) => `
      <tr><td>${esc(h.quizTitle)}</td><td>${h.score}/${h.totalPoints}</td><td>${h.percentage}%</td><td>${fmtDate(h.submittedAt)}</td>
      <td><button class="btn small" data-act="review" data-id="${h.attemptId}">Review answers</button></td></tr>`).join('')}</table>` : '<p class="muted">No attempts yet.</p>'}</section>`);
};
ACTIONS.review = async (el) => {
  state.ctx.review = await api(`/student/attempts/${el.dataset.id}/review`);
  return go('s-review');
};
VIEWS['s-review'] = async () => {
  const r = state.ctx.review;
  if (!r) { await go('s-results'); return; }
  render(`<div class="head"><div><h2>${esc(r.summary.quizTitle)}: review</h2><span class="muted">Score ${r.summary.score}/${r.summary.totalPoints} (${r.summary.percentage}%)</span></div>
      <button class="btn" data-act="go" data-view="s-results">Back to results</button></div>
    ${r.items.map((x, i) => `<section class="card"><div class="row item" style="border:0;padding:0"><strong>${i + 1}. ${esc(x.questionText)}</strong>
      <span class="${x.correct ? 'ok' : 'no'}">${x.correct ? 'Correct' : 'Wrong'}</span></div>
      <p>Your answer: <strong>${esc(x.yourAnswer)}</strong></p><p class="muted">Correct answer: ${x.correctAnswers.map(esc).join(' / ')}</p></section>`).join('')}`);
};

/* ------------------------------------------------------ global handlers */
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
