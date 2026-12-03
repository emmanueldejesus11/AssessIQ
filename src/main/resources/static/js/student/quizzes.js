'use strict';

/* quizzes.js - join a class, list and start quizzes */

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
