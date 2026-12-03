'use strict';

/* quizzes.js - create, edit, publish, close, delete quizzes */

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
