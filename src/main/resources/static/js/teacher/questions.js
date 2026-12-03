'use strict';

/* questions.js - add and delete questions, topics */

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
