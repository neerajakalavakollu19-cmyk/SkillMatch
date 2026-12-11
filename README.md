# SkillMatch

SkillMatch connects candidates, recruiters, and administrators in one recruitment workspace. Candidates prepare a profile, compare skills with open jobs, apply, and track interviews. Recruiters verify companies, publish approved roles, review applicants, and manage hiring. Administrators oversee verification, moderation, accounts, reports, and audit activity.

## Requirements

- JDK 21 with `javac`
- Maven 3.9 or later
- MySQL 8.4 or a compatible MySQL 8 server
- An SMTP account for email verification and password resets, or local demo mode
- A current browser

The application uses Spring Boot, Spring MVC with `ModelAndView` and Thymeleaf's `ViewResolver`, JSON REST controllers, Spring Security JWT bearer authentication, Spring Data JPA and Hibernate, MySQL, HTML, CSS, and vanilla JavaScript. Maven builds a single runnable JAR.

## Start locally

1. Run `database/01-database.sql` as a MySQL administrator. Create a dedicated MySQL account and grant it access to the new schema. For example, after choosing a password:

   ```sql
   CREATE USER 'skillmatch'@'localhost' IDENTIFIED BY 'replace-with-a-local-password';
   GRANT ALL PRIVILEGES ON skillmatch.* TO 'skillmatch'@'localhost';
   ```

2. For an explicit schema installation, run `mysql -u skillmatch -p skillmatch < database/02-schema.sql` and set `DB_DDL_MODE=validate`. The default `update` mode lets Hibernate create the tables in a fresh database.
3. Set your environment variables. The example below uses a generated local JWT secret and the demo email channel.

   ```sh
   export DB_URL='jdbc:mysql://localhost:3306/skillmatch?serverTimezone=UTC'
   export DB_USERNAME='skillmatch'
   export DB_PASSWORD='your-local-database-password'
   export JWT_SECRET="$(openssl rand -hex 32)"
   export ADMIN_EMAIL='admin@example.test'
   export ADMIN_PASSWORD='choose-a-unique-admin-password'
   export APP_BASE_URL='http://localhost:8080'
   export DEMO_MAIL=true
   mvn clean verify
   java -jar target/skillmatch-1.0.0.jar
   ```

4. Open `http://localhost:8080`. Sign in as the configured administrator or register a candidate and recruiter. Demo registration, verification resend, and password reset display their action links in the browser. Admin bootstrap only runs when credentials are configured and the email does not already exist.

Verify both new accounts. As the recruiter, add a company, provide supporting details and optionally attach a document, then submit for verification. As the administrator, verify the company. Create a recruiter job draft, submit it, approve it as admin, and publish from the recruiter workspace. As the candidate, enter personal details, education, a technical skill and a resume, activate availability, then apply. The recruiter can shortlist the application and schedule an interview. Notifications and application history update as the workflow progresses.

## Configuration

| Environment variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/skillmatch?serverTimezone=UTC` | MySQL JDBC URL |
| `DB_USERNAME`, `DB_PASSWORD` | `skillmatch`, empty | MySQL credentials |
| `DB_DDL_MODE` | `update` | Hibernate schema mode |
| `JWT_SECRET` | Required | Secret with at least 32 bytes for HS256 |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Empty | Initial administrator credentials |
| `APP_BASE_URL` | `http://localhost:8080` | Origin for links in account emails |
| `PORT` | `8080` | Application port |
| `FILE_STORAGE` | `./skillmatch-files` | Private upload directory |
| `MAX_FILE_SIZE`, `MAX_UPLOAD_SIZE` | `5MB`, `6MB` | Multipart limits |
| `DEMO_MAIL` | `false` | Displays one-time links in API responses for local demonstrations |
| `SMTP_HOST`, `SMTP_PORT` | `localhost`, `25` | Email server |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | Empty | SMTP credentials |
| `SMTP_AUTH`, `SMTP_STARTTLS` | `false` | Enable provider authentication and STARTTLS |
| `SMTP_FROM` | `no-reply@skillmatch.local` | Sender address accepted by your mail server |

Use the same JWT secret across restarts if existing browser sessions should remain valid. Each token expires after two hours. Signing out, resetting a password, or changing account access invalidates all existing JWTs for the account. Back up MySQL and the private file directory together. Configure HTTPS, authenticated SMTP, and a reviewed database migration strategy before exposing a deployment.

## Eclipse import

1. Install a current Eclipse IDE for Enterprise Java and Web Developers with Maven integration. Under **Window → Preferences → Java → Installed JREs**, add and select a JDK 21.
2. Extract the ZIP. Select **File → Import → Maven → Existing Maven Projects**. Choose the extracted `skillmatch` directory containing `pom.xml`, select the project, and click **Finish**.
3. Right-click the project and select **Maven → Update Project** if dependency resolution is pending. Check that the project compiler compliance level and launch JRE are 21.
4. Open **Run → Run Configurations → Java Application**, set the main class to `com.skillmatch.SkillMatch`, and add the database, JWT, admin, and mail values on the **Environment** tab. On Windows you can also set them in PowerShell using `$env:JWT_SECRET = 'your-generated-secret'` and equivalent assignments for the other variables.
5. Run the configuration and open the configured app port. To run tests in Eclipse, select **Run As → Maven test**.

## Testing

`mvn clean verify` compiles the project, runs Spring MVC integration tests against a disposable H2 database, and builds the executable JAR. The production runtime uses MySQL. To rerun the same suite against MySQL, use an **empty disposable schema**. The tests create and drop mapped tables.

```sh
mvn test \
  -Dtest.db.url='jdbc:mysql://localhost:3306/skillmatch_test?serverTimezone=UTC' \
  -Dtest.db.username='skillmatch_test' \
  -Dtest.db.password='your-test-db-password'
```

See [architecture and workflow decisions](docs/architecture.md) and the [API guide](docs/api.md). API metadata is available at `/v3/api-docs` with Swagger UI at `/swagger-ui/index.html`.

Office photograph sourced from [Unsplash](https://images.unsplash.com/photo-1524758631624-e2822e304c36).
