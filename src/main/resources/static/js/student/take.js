'use strict';

/* take.js - timed quiz, submit, instant score */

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
