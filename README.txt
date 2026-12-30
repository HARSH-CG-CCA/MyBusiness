MyBusiness - local UC4 baseline

Use fictional data only. The demo accepts any email as a simulated BankID
identity, including the internal staff account. Never expose it publicly or
connect it to live customer systems. No external messages are sent.

Windows: install JDK 21 and Node 22.12+ (or Node 24). From this folder run:
  npm ci
  npm start
Open http://127.0.0.1:8097 and stop with Ctrl+C. Maven is bootstrapped by
the wrapper. Use npm test for the API tests (isolated in-memory H2).
For a self-contained Java application including the frontend, run in order:
  npm run build
  .\mvnw.cmd package
  java -jar .\target\mybusiness-1.0.0.jar

Database options
  npm start uses a separate local H2 file under data. It does not sync with
  PostgreSQL. Stop any previous instance before starting a new one.
  For PostgreSQL 18 on localhost:5432, database MyBusiness, use PowerShell:
    $login = Get-Credential
    $env:DB_USER = $login.UserName
    $env:DB_PASSWORD = $login.GetNetworkCredential().Password
    npm run start:postgres
  Or run the packaged build after setting those variables:
    java -jar .\target\mybusiness-1.0.0.jar --spring.profiles.active=postgres
  Use a dedicated demo account with permission to create and own the
  mybusiness_demo schema. Do not use a production or shared data schema.
  Close the terminal after stopping the application to clear its environment.

  A fresh schema is populated automatically. The uc4-v1 marker protects
  user changes across restarts. To restore the supplied PostgreSQL snapshot
  instead, use an empty database before first startup (PostgreSQL 18 tools):
    pg_restore -h localhost -U <user> -d MyBusiness --no-owner --exit-on-error MyBusiness-UC4.dump
  Do not restore over the running demo. Invitation expiry times in the
  snapshot are absolute; create new invitations for fresh acceptance tests.

Manual scenarios
  Sign in opens the simulated sign-in dialog. Create MyBusiness account
  opens it with the applicant selected and leads to Registrations.
  English is the default. SV/EN switches the public page only.
  Superuser: manage Nordic Studio AB. Invite a fictional email, sign out,
  sign in with that email and accept under My inbox. Invitations last 7 days.
  Scoped administrator: manage only non-admin Stockholm / Mobile accounts
  within Orders and Subscriptions. Finance user: inspect own profile.
  Applicant (alex@example.test): register Birch & Co AB for automatic
  approval. Other organizations require a staff decision.
  Internal admin: review registrations or create a group directly and
  invite its first superuser. Only the current customer superuser may
  transfer control. All roles, mappings and scopes are example policies.

Business services (fictional records, SEK)
  Superuser: view all services, pause or resume subscriptions, place or
  cancel submitted orders and download plain-text invoices.
  Finance user: view and download Gothenburg broadband invoices.
  Purchaser + viewer: order mobile plans at either site and read mobile
  subscriptions. Viewer: read Stockholm mobile subscriptions only.
  Administrator alone grants user management, not service access.
  Internal admin cannot open customer business records directly.
  The API checks current group membership, application, action, site
  and product. Sample records cover 22 active groups.
  Orders are local only; no external fulfilment, payment or provisioning.

UC4 baseline scenarios for portal onboarding
  Aurora superuser: search 25 profiles and 10 historical or active invitations.
  Multi-company user: switch between Aurora Design (Viewer) and Baltic
  Shipping (Finance). The same user has different rights in 20 groups.
  Pending applicant: use Internal admin > Registrations to review Viken Labs.
  Rejected applicant: inspect the Mora Works decision.
  Pending invitation and Expired invitation: compare My inbox actions.
  Sign out between identities. The same browser shares one session.

REST entry points (JSON, same-site session cookie)
  POST /api/session with {"email":"elin@example.test","verified":true}
  GET /api/workspace lists permitted groups, roles, applications and inbox.
  GET /api/groups/{org} returns scoped profiles, invitations and permissions.
  POST /api/groups/{org}/invitations accepts name, email and arrays for
  roles, sites, products and apps. PUT /api/groups/{org}/profiles/{id}
  accepts the same fields with unchanged identity. DELETE removes access.
  DELETE /api/groups/{org}/invitations/{id} cancels a pending invitation.
  POST /api/invitations/{id}/accept requires the recipient's session.
  POST /api/registrations accepts org and name. Staff use POST
  /api/registrations/{id}/decision with {"approve":true} or {"approve":false}.
  POST /api/groups accepts org for staff creation of a customer group.
  GET /api/groups/{org}/business/{app} lists scoped service records.
  DELETE /api/session signs out.

Source map
  frontend: React portal, customer and internal admin views.
  src/main/java/demo: Spring MVC REST endpoints under /api in MyBusiness,
  group and access rules in Sra, invitation and registration services.
  src/main/resources: JDBC settings and shared H2/PostgreSQL schema.
  src/test/java/demo: HTTP integration tests.

No AI assistant, guided onboarding, external identity, PIM, email gateway
or production service integration is included.
