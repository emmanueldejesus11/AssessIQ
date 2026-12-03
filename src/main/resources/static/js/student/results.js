'use strict';

/* results.js - score history, topics, review answers */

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
