'use strict';

/* classes.js - classes, roster, add/remove students */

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
