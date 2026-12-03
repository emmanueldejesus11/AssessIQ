# AssessIQ Backend

Spring Boot backend for **AssessIQ: A Smart Assessment and Progress Analytics Platform**.

| | |
|---|---|
| Group | `com.csit321g2.ler` (CSIT321, section G2, group LER) |
| Artifact | `assessiq` |
| Base package | `com.csit321g2.ler.assessiq` |
| Stack | Java 17, Spring Boot 3.3.5, Spring Data JPA, Bean Validation, H2 (default) / MySQL |

## Run

```bash
mvn spring-boot:run                                   # in-memory H2, no setup
mvn spring-boot:run -Dspring-boot.run.profiles=mysql  # MySQL (edit application-mysql.properties first)
```

API: `http://localhost:8080/api` - H2 console: `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:assessiq`, user `sa`, empty password)

Demo data is created on first start:

| Role | Email | Password |
|---|---|---|
| Teacher | teacher@assessiq.com | teacher123 |
| Student | student@assessiq.com | student123 |

Class join code: `IP-G2`. A published quiz ("Week 1 Quiz", 15 minutes, 3 questions) is already in that class.

## User interface

The UI is plain HTML/CSS/JavaScript in `src/main/resources/static/` (no Node or build step). Spring Boot serves it,
so the same `mvn spring-boot:run` starts both the API and the screens. After the server starts, open **http://localhost:8080**.

| Role | Screens |
|---|---|
| Teacher | Classes (create, roster, add/remove students by email) - Quizzes (create, edit, publish, close/reopen, delete) - Questions (multiple choice, true/false, short answer, topics) - Question bank (search, copy into a quiz) - Reports (class average, weak topics, question difficulty, CSV download) |
| Student | My quizzes (join a class by code, start a timed quiz) - Take quiz (countdown, auto-submit at 0:00, instant score) - My results (score history, topic performance, topics to review, answer review after the quiz closes) |

Use the "teacher" / "student" demo links on the login screen to try it quickly.

UI folder layout (`src/main/resources/static/`):

```
index.html            page shell; loads the scripts below in this order
css/
  styles.css          all styling
js/
  core.js             shared state, helpers, toast messages, API and CSV download
  router.js           navigation and page switching, start-up (boot)
  auth.js             login / register screens, session, logout
  teacher/
    classes.js        classes and student roster
    quizzes.js        create, edit, publish, close, delete quizzes
    questions.js      add / delete questions, topics
    bank.js           question bank search and copy
    reports.js        dashboards and CSV download
  student/
    quizzes.js        join a class, start a quiz
    take.js           timed quiz, submit, instant score
    results.js        score history, topics to review, answer review
  main.js             click / submit / change handlers and application start
```

To add a screen: create a file in `js/teacher/` or `js/student/`, register it with `VIEWS['name'] = ...`, and add a `<script>` line in `index.html` before `main.js`.

## Authentication and roles

`POST /api/auth/login` returns a `token`. Send it on every other call: `Authorization: Bearer <token>`.

- **TEACHER**: can call every endpoint.
- **STUDENT**: only `/api/student/**`, `GET /api/dashboard/student`, and `GET /api/topics`.
- Passwords are hashed with BCrypt. Tokens are kept in memory (cleared on restart).

## Core-entity CRUD (teacher)

Each entity has `POST /`, `GET /`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`. Relations are sent as `{"id": n}` references.

| Entity | Base path | Extra endpoints |
|---|---|---|
| User | `/api/users` | `GET /me` (POST takes `fullName, email, password, role`) |
| Class | `/api/classes` | `GET /mine` (owner defaults to the logged-in teacher) |
| Enrollment | `/api/enrollments` | `GET /by-class/{classId}` |
| Topic | `/api/topics` | |
| Quiz | `/api/quizzes` | `GET /by-class/{classId}` |
| Question | `/api/questions` | `GET /by-quiz/{quizId}`; `choices` can be sent inside the POST body |
| Choice | `/api/choices` | `GET /by-question/{questionId}` |
| Attempt | `/api/attempts` | `GET /by-student/{id}`, `GET /by-quiz/{id}` |
| Answer | `/api/answers` | `GET /by-attempt/{id}` |

## Must-have requirement endpoints

| Requirement | Endpoint |
|---|---|
| Registration and login with roles | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout` |
| Teacher creates/edits/deletes topic-tagged quizzes | `/api/quizzes`, `/api/questions`, `/api/choices`, `/api/topics` |
| Students take timed quizzes | `GET /api/student/quizzes`, `POST /api/student/quizzes/{quizId}/start` |
| Automatic grading, instant score | `POST /api/student/attempts/{attemptId}/submit` |
| Store every attempt and result | `attempts` and `answers` tables; `GET /api/student/attempts`, `GET /api/student/attempts/{id}` |
| Student dashboard (history, topics) | `GET /api/dashboard/student` |
| Teacher dashboard (averages, weak topics, difficulty) | `GET /api/dashboard/teacher/quizzes/{quizId}`, `GET /api/dashboard/teacher/classes/{classId}` |

Students can also join a class with `POST /api/student/classes/join` (`{"sectionCode": "IP-G2"}`).

### Grading rules
- Multiple choice and true/false: correct when the selected choice has `correct = true`.
- Short answer: correct when the text equals (ignoring case and outer spaces) any choice with `correct = true`. These choices are the accepted answers and are never sent to students.
- Unanswered questions score 0. Score = sum of `points` of correct questions.
- The quiz time limit is enforced on submit (30 seconds of grace). `timeLimitMinutes = 0` means no limit.
- Correct answers are never exposed to students at start time or in results.

## Quick test (curl)

```bash
# 1. log in as student
curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"student@assessiq.com","password":"student123"}'

# 2. list quizzes, start quiz 1 (copy the token from step 1)
curl -s localhost:8080/api/student/quizzes -H "Authorization: Bearer TOKEN"
curl -s -X POST localhost:8080/api/student/quizzes/1/start -H "Authorization: Bearer TOKEN"

# 3. submit (use the attemptId and choice ids returned by start)
curl -s -X POST localhost:8080/api/student/attempts/1/submit \
  -H "Authorization: Bearer TOKEN" -H "Content-Type: application/json" \
  -d '{"answers":[{"questionId":1,"selectedChoiceId":1},{"questionId":2,"selectedChoiceId":6},{"questionId":3,"answerText":"structured query language"}]}'

# 4. student dashboard
curl -s localhost:8080/api/dashboard/student -H "Authorization: Bearer TOKEN"
```

Teacher: log in as `teacher@assessiq.com`, then call `GET /api/dashboard/teacher/quizzes/1`.

Create a quiz with questions in one call (teacher):

```json
POST /api/questions
{
  "quiz": {"id": 1}, "topic": {"id": 1},
  "questionText": "Which collection keeps insertion order?",
  "questionType": "MULTIPLE_CHOICE", "points": 2,
  "choices": [
    {"choiceText": "ArrayList", "correct": true},
    {"choiceText": "HashSet", "correct": false}
  ]
}
```

## Should-have requirement endpoints

| Requirement | How it works |
|---|---|
| Export results as CSV | `GET /api/export/quizzes/{quizId}/results.csv`, `GET /api/export/classes/{classId}/results.csv` (owner teacher only; spreadsheet formulas are neutralised) |
| Randomize question and answer order | `randomizeOrder` on the quiz (default `true`). `start` shuffles the questions and multiple-choice options; true/false keeps its order |
| Question bank | `GET /api/question-bank?topicId=&keyword=` lists the teacher's questions; `POST /api/question-bank/{questionId}/copy-to/{quizId}` copies a question with its choices |
| Review answers after the quiz closes | `POST /api/quizzes/{id}/close` (or set `closeAt`), then the student calls `GET /api/student/attempts/{attemptId}/review`. Before closing it returns 403. Closed quizzes cannot be started |
| Classes/sections | `GET/POST /api/classes/{classId}/students` (add by `{"email": "..."}`), `DELETE /api/classes/{classId}/students/{studentId}`; students can also join with the section code |

Nice-to-have that needs no AI model: `GET /api/dashboard/student/recommendations` lists topics below 70%, weakest first.
The AI features (feedback, AI-assisted grading, question generation) are planned only; the course makes their backend optional.

## Errors
Errors return JSON `{timestamp, status, error, message}`: 400 validation/bad input, 401 not logged in, 403 wrong role or not owner, 404 not found, 409 duplicate value or record still referenced.

## Notes and assumptions
- `quizzes.randomize_order` and `quizzes.close_at`, and `attempts.total_points`, are extra columns (not in the ERD) so percentages stay correct if questions are edited later.
- Registration is open to both roles for demo purposes; restrict TEACHER sign-up before real use.
- The `Class` entity is named `SchoolClass` in code (`Class` clashes with `java.lang.Class`); its table is `classes`.
