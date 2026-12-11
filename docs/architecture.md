# Architecture and workflow decisions

The supplied KT was a planning baseline. Its React design was adapted to the requested server-rendered stack. Spring MVC controllers return `ModelAndView` instances resolved to Thymeleaf templates. A same-origin vanilla JavaScript client submits JSON or multipart requests to the REST layer and renders the role workspaces. REST controllers and services map records to explicit JSON projections. JPA entities are internal. The PDF listed screens and fields without visual mockups.

## Data model

```mermaid
erDiagram
    ACCOUNTS ||--o| PROFILES : owns
    ACCOUNTS ||--o{ ACCOUNT_TOKENS : receives
    ACCOUNTS ||--o{ COMPANIES : represents
    ACCOUNTS ||--o{ JOBS : creates
    COMPANIES ||--o{ JOBS : posts
    ACCOUNTS ||--o{ APPLICATIONS : submits
    JOBS ||--o{ APPLICATIONS : receives
    APPLICATIONS ||--o{ APPLICATION_HISTORY : tracks
    APPLICATIONS ||--o{ INTERVIEWS : schedules
    ACCOUNTS ||--o{ SAVED_JOBS : bookmarks
    JOBS ||--o{ SAVED_JOBS : saved_as
    ACCOUNTS ||--o{ NOTIFICATIONS : receives
    ACCOUNTS ||--o{ STORED_FILES : owns
    ACCOUNTS ||--o{ AUDIT_LOGS : acts
    ACCOUNTS ||--o{ CONTENT_REPORTS : reports
    JOBS ||--o{ CONTENT_REPORTS : is_reported
```

Profile subsections and job description fields are validated structured documents stored with their parent rows. Optional social links are nullable within profile data. Portfolio file subjects reference stable project IDs within the owning profile. Company documents reference their company and share the private upload store. Resume versions have immutable generated storage keys. The profile tracks the current version. Role is a single enum on each account. A recruiter owns each company record and posting. Reports and match results are computed from current records. Moderation and job state history are stored in the audit log.

## Policies

- Email addresses are normalized and unique. Passwords use BCrypt. One-time account links expire, are stored as hashes, and cannot be reused. JWTs carry an account identifier and revocation version. Spring Security resolves current account access on protected requests.
- Candidate availability requires a verified email, phone, city, state, education, a technical skill, and a resume. Projects and social links are optional. The candidate can deactivate availability while retaining applications and history.
- Companies follow draft → pending → verified or rejected. Supporting text is required for submission. Editing company details starts a new review cycle and temporarily hides associated postings.
- Jobs follow draft → pending → approved → open. Candidates only see open, approved, unexpired jobs from verified companies with enabled owners in search results. Deadlines are inclusive through the UTC date. Recruiters can pause, reopen, or close eligible postings. Administrators can reject or deactivate with a reason. Moderation is required for all jobs.
- Only the owning recruiter can review applicants, access applicant files, and operate interviews. Administrators can see application activity and verify company documents. Resume and candidate file access stays with the candidate and eligible recruiters.
- Portable previews are available for PDFs and images. DOCX previews show extracted text. Download the original document to see its formatting.
- The in-app notification channel handles hiring updates and interview reminders within 24 hours. SMTP handles verification and password reset.
- Manual content reporting and audit review are available in the admin workspace. No automated abuse-detection or assessment verification system is included. Skills entered by candidates are marked self-declared.

## Application transitions

| Current state | Allowed next states |
| --- | --- |
| Applied | Under review, shortlisted, rejected |
| Under review | Shortlisted, rejected |
| Shortlisted | Interview scheduled, selected, rejected |
| Interview scheduled | Shortlisted on cancellation, interview completed, rejected |
| Interview completed | Interview scheduled for another round, selected, rejected |
| Selected or rejected | Terminal |

Application transitions, history, audit, and notifications share a transaction. Rejecting an application cancels scheduled interviews. Scheduling, rescheduling, and cancellation are separate interview actions. Interviewers can complete interviews after their start time and store private feedback. Completed feedback is visible to the job's recruiter.

## Explainable matching

Required-skill coverage is the percentage of distinct job skills present in a candidate's profile after case and whitespace normalization. The evaluation score assigns up to 70 points to skill coverage, 15 to meeting the minimum experience, 10 to meeting the stated qualification, and 5 to matching preferred location. An unspecified qualification or location preference earns its full contribution. Each component is visible to recruiters. Candidates see matched and missing skills and learning actions. Hiring decisions are manual.

## Implementation scope

The KT's schema and REST endpoint list were proposed. The project uses a simpler initial schema and explicit service policies. Features marked for later extension in the KT, including external assessments, resume parsing, cloud deployment, and external integrations, are outside this release.
