# REST API guide

Requests use the `/api` prefix. Send JSON with `Content-Type: application/json` unless the endpoint accepts multipart form data. Authenticated requests require `Authorization: Bearer <token>`. A list returning pagination includes `items`, zero-based `page`, `pages`, and `total`. Invalid inputs return a problem detail where available. Ownership and roles are checked on the server.

## Account

| Method | Path | Request |
| --- | --- | --- |
| POST | `/candidates/register`, `/recruiters/register` | `name, email, password` |
| POST | `/auth/login` | `email, password`; returns `token, user` |
| GET | `/auth/me` | Current account |
| POST | `/auth/verify` | `token` |
| POST | `/auth/resend` | Current account |
| POST | `/auth/forgot` | `email` |
| POST | `/auth/reset` | `token, password` |
| POST | `/auth/logout` | Revokes access tokens for current account |

## Candidate and shared recruitment

| Method | Path | Input |
| --- | --- | --- |
| GET, PUT | `/candidates/profile` | Profile projection or full profile update |
| POST | `/candidates/activate`, `/candidates/deactivate` | Current account |
| GET | `/jobs` | `title, skill, location, employment, experience, salaryMin, salaryMax, page` |
| GET | `/jobs/{id}` | Job details, subject to access |
| GET | `/candidates/saved` | Saved jobs |
| PUT, DELETE | `/candidates/saved/{jobId}` | Save or unsave job |
| GET | `/candidates/match/{jobId}` | Skills and suggestions |
| POST | `/candidates/report/{jobId}` | `reason` |
| GET, POST | `/applications` | GET filters by `status, jobId, page`; POST takes `jobId` |
| GET | `/applications/{id}` | Application history and role-appropriate details |
| PATCH | `/applications/{id}/status` | Recruiter sends `status, reason` |
| GET | `/interviews` | Interview list for the current user |
| GET | `/dashboard` | Role metrics, status counts and recent activity |
| GET, PATCH | `/notifications`, `/notifications/{id}` | List and mark read |
| GET, POST | `/files?purpose=resume` | File metadata or multipart upload with a `file` part |
| GET | `/files/{id}?preview=true` | Authorized streamed file |

The profile update includes `name, phone, city, state, address, careerStage, years, locationPreference, linkedin, github, leetcode`, and arrays for `education, experience, skills, projects, internships, certifications`. Use the profile form or its existing GET response to see optional fields. Education rows require `qualification, college`. Skills require `name, type, proficiency`. Projects require `title, description`; preserve their server-generated IDs on edits. File purposes are `resume, photo, project, company`. Supply `subject` for a project ID or company ID.

## Recruiter

| Method | Path | Input |
| --- | --- | --- |
| GET, POST | `/recruiter/companies` | List or create a company |
| PUT | `/recruiter/companies/{id}` | Replace company details |
| POST | `/recruiter/companies/{id}/submit` | Submit company for verification |
| GET | `/recruiter/jobs` | Owned jobs |
| POST | `/jobs` | Create job draft |
| PUT | `/recruiter/jobs/{id}` | Update draft |
| POST | `/recruiter/jobs/{id}/{action}` | `submit, publish, deactivate, close`; send an empty JSON object when no reason is needed |
| GET | `/recruiter/applicants` | Filters `jobId, status, page` |
| POST | `/recruiter/applicants/{id}/interviews` | `time, zone, mode, venue, instructions` |
| PATCH | `/recruiter/applicants/{id}/interviews/{interviewId}/{action}` | `reschedule, cancel, complete, feedback` |
| GET | `/recruiter/reports` | Job and hiring counts |

Company details include `name, industry, location, phone, designation, description, website, logo, linkedin, github, evidence`. Job drafts take `companyId, title, location, employment, deadline, experienceMin, experienceMax, salaryMin, salaryMax, vacancies, skills, description, responsibilities, education`. Send `skills` as a comma-separated string, salaries as integers, and `deadline` as an ISO calendar date. Interviews take an ISO local date-time with an IANA time zone, mode `VIRTUAL`, `IN_PERSON`, or `PHONE`, and meeting or venue details. Rescheduling repeats the schedule payload and adds a reason. Cancel requires a reason; feedback requires a feedback string.

## Administrator

| Method | Path | Input |
| --- | --- | --- |
| GET | `/admin/dashboard` | Platform statistics |
| GET | `/admin/candidates`, `/admin/recruiters` | `q, page` |
| PATCH | `/admin/accounts/{id}` | `status` is `ENABLE` or `DISABLE`; include a reason |
| GET | `/admin/companies`, `/admin/jobs` | Current moderation records |
| PATCH | `/admin/companies/{id}/{action}` | `verify` or `reject`; reason required on rejection |
| PATCH | `/admin/jobs/{id}/{action}` | `approve, reject, deactivate`; reason required on rejection or deactivation |
| GET | `/admin/reports`, `/admin/audit`, `/admin/flags` | Reporting, audit, content flags |
| PATCH | `/admin/flags/{id}` | Resolution `reason` |
