'use strict';

/* reports.js - class average, weak topics, question difficulty, CSV */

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
