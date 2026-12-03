'use strict';

/* bank.js - search and copy questions between quizzes */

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
