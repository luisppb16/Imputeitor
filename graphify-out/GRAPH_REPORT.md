# Graph Report - Imputeitor (2026-12-13)

## Corpus Check

- 180 files · ~55,226 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 11 file(s) not represented in the graph (top: (none) 6, .conf 1, .example 1)

## Summary

- 1951 nodes · 5842 edges · 118 communities (67 shown, 51 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 594 edges (avg confidence: 0.85)
- Token cost: 205,890 input · 0 output

## Community Hubs (Navigation)

- User Creation & Role Tests
- Frontend Dependencies & ESLint
- Test Coverage & Quality Policy
- Time-tracking DTOs
- React App Components
- User REST Controller
- Global Exception Handling
- Backend Unit Test Suite
- Frontend App Logic
- Time-entry Approvals Model
- System Roles & Integration Tests
- TimeEntry Domain Model
- JWT Authentication
- JPA Domain Entities
- Auth & Email Services
- User Account Service
- Hierarchy Service
- Project Management
- Audit Events
- PDF Rendering (PdfPainter)
- Weekly Target Config
- Audit Event Types
- Audit Integration Tests
- E2E Test Fixtures
- REST Controllers
- E2E Stack Script
- Spring Security Config
- JPA Repositories
- User Service Tests
- User Entity & Queries
- Auth Recovery Integration Tests
- API Response DTOs
- Spring UserDetails
- TS App Config
- Account Activation Token
- Frontend API Client
- React Panels & Dialogs
- Account Activation Requests
- Password Change & Reset
- Backend Environment Variables
- TS Node Config
- Service Layer Wiring
- Time Tracking Service
- TimeEntry Mapper
- Time Tracking Service Tests
- User Update & Bulk Import
- Report Generation Tests
- Auth REST Controller
- Project Entity & Repository
- E2E Environment Config
- Password Reset Token
- User Presence & Details
- Hierarchy History
- User Management Integration Tests
- JWT Provider Tests
- Time Entry Validation Tests
- Login Flow & Tests
- Audit Configuration
- Report Generator
- Hibernate & Flyway Config
- Time Entry Concurrency Tests
- Time Entry Mutation Tests
- Docker Compose Build
- Approval UI Logic
- CI Workflow Config
- JWT & Activation Config
- Actuator Management Config
- SMTP Mail Config
- Postgres Container
- Account Activation UI
- Hierarchy Controller
- Time Entry Response DTOs
- App Configuration YAML
- Postgres Docker Service
- Password Recovery UI
- Activation Email Dispatch
- Project Management Tests
- Docker Compose Services
- CI Workflow Steps
- Schema & Health Tests
- Docker Compose Backend/Frontend
- Docker Healthchecks
- E2E CI Job
- Postgres CI Service
- CI Setup Steps
- Hierarchy Service Tests
- Hierarchy Integration Tests
- Spring Boot Application
- Hierarchy Create Tests
- API Response Tests
- Smoke Test Script
- Forgot Password Flow
- Frontend CI Job
- Entry Approval Request
- Corporate Email Restrictions
- Datasource Config
- Multipart Upload Config
- Project Create Tests
- Dialog Callbacks
- CI Triggers
- DB Restore & Rollback Scripts
- Notification Props
- Notification Callbacks
- Root TS Config
- DB Backup Script
- Seed Data Script
- Favicon Logo Asset
- Icon Sprite Asset
- Hero Illustration Asset
- React Logo Asset
- Vite Logo Asset

## God Nodes (most connected - your core abstractions)

1. `User` - 86 edges
2. `ApiResponse` - 67 edges
3. `AbstractIntegrationTest` - 61 edges
4. `TimeEntry` - 58 edges
5. `Project` - 52 edges
6. `AppUserDetails` - 52 edges
7. `App()` - 48 edges
8. `UserRepository` - 42 edges
9. `errorMessage()` - 42 edges
10. `AuditApplicationService` - 40 edges

## Surprising Connections (you probably didn't know these)

- `Administrator Activation Procedure` --semantically_similar_to-->
  `Account Activation by Email`  [INFERRED] [semantically similar]
  docs/runbook.md → README.md
- `SPA Query-String Routing Without Router` --semantically_similar_to-->
  `Frontend Query-String Access Routes`  [INFERRED] [semantically similar]
  README.md → frontend/README.md
- `React 19 Frontend SPA` --semantically_similar_to--> `React 19 TypeScript Vite SPA`  [INFERRED] [semantically similar]
  README.md → frontend/README.md
- `Seed Service` --semantically_similar_to--> `Idempotent Seed Data`  [INFERRED] [semantically similar]
  docs/runbook.md → README.md
- `TimeTrackingApplicationService Coverage Gap` --conceptually_related_to--> `Time Entry Imputation`  [INFERRED]
  docs/coverage.md → README.md

## Import Cycles

- None detected.

## Hyperedges (group relationships)

- **Authentication and Account Access Flow** — readme_jwt_auth, readme_account_activation, readme_password_reset,
  docs_runbook_admin_activation, docs_coverage_jwtauthfilter, docs_coverage_jwttokenprovider [INFERRED 0.85]
- **Coverage and Quality Gate System** — readme_coverage_gate, docs_coverage_policy, docs_coverage_ratchet,
  docs_coverage_jacoco_exclusions, docs_coverage_risk_gaps [INFERRED 0.85]
- **Deployment and Operations Flow** — readme_docker_compose, docs_runbook_health_check, docs_runbook_smoke_test,
  docs_runbook_backup, docs_runbook_restore_rollback, docs_runbook_seed_service [INFERRED 0.85]

## Communities (118 total, 51 thin omitted)

### Community 0 - "User Creation & Role Tests"

Cohesion: 0.04
Nodes (11): CreateUser, CanViewUser, SendActivationEmail, SendPasswordResetEmail, SendWelcomeEmail, Log,
QueryOperations, DoFilterInternal (+3 more)

### Community 1 - "Frontend Dependencies & ESLint"

Cohesion: 0.05
Nodes (49): dependencies, react@^19.2.4, react-dom@^19.2.4, devDependencies, eslint@^9.39.4, @eslint/js@^9.39.4,
eslint-plugin-react-hooks@^7.0.1, eslint-plugin-react-refresh@^0.5.2 (+41 more)

### Community 2 - "Test Coverage & Quality Policy"

Cohesion: 0.08
Nodes (42): Coverage Documentation, JwtAuthFilter Coverage, JwtTokenProvider Coverage, PIT Mutation Testing Next Step,
Coverage Policy, ProjectApplicationService Coverage Gap, ReportApplicationService Coverage Gap, Coverage Risk Gaps (+34
more)

### Community 3 - "Time-tracking DTOs"

Cohesion: 0.10
Nodes (8): EntryLine, SaveEntriesRequest, TimeEntryStatus, APPROVED, CLOSED, PENDING, REJECTED, TimeTrackingIT

### Community 4 - "React App Components"

Cohesion: 0.07
Nodes (37): AuthView, EditableEntryLine, emptyLine(), emptyNewProject, emptyNewUser, endOfWeekIso(), exportSectionMeta,
ExportSections (+29 more)

### Community 5 - "User REST Controller"

Cohesion: 0.14
Nodes (3): UserController, ProjectController, AuditController

### Community 6 - "Global Exception Handling"

Cohesion: 0.12
Nodes (5): ApiResponse, GlobalExceptionHandler, GlobalExceptionHandlerTest, HandleValidation, ValidationTarget

### Community 7 - "Backend Unit Test Suite"

Cohesion: 0.21
Nodes (3): EmailApplicationServiceTest, ProjectApplicationServiceTest, AuditApplicationServiceTest

### Community 8 - "Frontend App Logic"

Cohesion: 0.09
Nodes (36): App(), createHierarchyLink(), createProject(), createUser(), deleteHierarchyLink(), handleLogin(),
importProjectsCsv(), importUsersCsv() (+28 more)

### Community 9 - "Time-entry Approvals Model"

Cohesion: 0.14
Nodes (6): BulkApprovalRequest, UpdateTimeEntryRequest, Approval, DeleteEntry, ReadOperations, UpdateEntry

### Community 10 - "System Roles & Integration Tests"

Cohesion: 0.21
Nodes (3): SystemRole, ADMIN, USER

### Community 11 - "TimeEntry Domain Model"

Cohesion: 0.13
Nodes (3): TimeEntry, TimeEntrySpecifications, TimeEntryTest

### Community 12 - "JWT Authentication"

Cohesion: 0.10
Nodes (3): JwtAuthFilter, JwtTokenProvider, JwtAuthFilterTest

### Community 14 - "Auth & Email Services"

Cohesion: 0.18
Nodes (6): AccountActivationService, AuthApplicationService, EmailApplicationService, AuditApplicationService,
AccountActivationServiceTest, AuthApplicationServiceTest

### Community 16 - "Hierarchy Service"

Cohesion: 0.14
Nodes (4): HierarchyApplicationService, HierarchyLink, HierarchyLinkRepository, HierarchyVisibilityService

### Community 17 - "Project Management"

Cohesion: 0.10
Nodes (5): CreateProjectRequest, ProjectDto, UpdateProjectRequest, BulkImportProjects, UpdateProject

### Community 20 - "Weekly Target Config"

Cohesion: 0.13
Nodes (5): WeeklyTargetConfigDto, ProjectApplicationService, WeeklyTargetConfig, ProjectWeekKey,
WeeklyTargetConfigOperations

### Community 21 - "Audit Event Types"

Cohesion: 0.08
Nodes (25): AuditEventType, ACCOUNT_ACTIVATED, ACTIVATION_EMAIL_SENT, APPROVE_TIME_ENTRY, CLOSE_TIME_ENTRY,
CONFIG_CHANGE, CREATE_PROJECT, CREATE_USER (+17 more)

### Community 23 - "E2E Test Fixtures"

Cohesion: 0.14
Nodes (20): fixtures, E2EFixtures, FIXTURES_PATH, readFixtures(), activateAccount(), api(), ApiEnvelope, createEmployee
() (+12 more)

### Community 25 - "E2E Stack Script"

Cohesion: 0.09
Nodes (24): ACTIVATION_LOG_TOKEN, ACTIVATION_TOKEN_HOURS, BACKEND_PORT, cleanup(), compose(), COMPOSE_PROJECT_NAME,
CONTAINER_PREFIX, DB_NAME (+16 more)

### Community 27 - "JPA Repositories"

Cohesion: 0.20
Nodes (5): AccountActivationTokenRepository, PasswordResetTokenRepository, WeeklyTargetConfigRepository,
AuditConfigRepository, TimeEntryRepository

### Community 28 - "User Service Tests"

Cohesion: 0.12
Nodes (12): GetMe, Logout, UserApplicationServiceTest, GetUserStats, ListAllActiveUsers, ListUsers, ResetUserPassword,
HierarchyVisibilityServiceTest (+4 more)

### Community 30 - "Auth Recovery Integration Tests"

Cohesion: 0.14
Nodes (3): AuthRecoveryIT, ReportExportIT, AbstractIntegrationTest

### Community 31 - "API Response DTOs"

Cohesion: 0.27
Nodes (6): BulkImportResult, CreateHierarchyLinkRequest, HierarchyLinkDto, LoginResponse, UserDto, UserStatsDto

### Community 32 - "Spring UserDetails"

Cohesion: 0.19
Nodes (3): AppUserDetails, TimeTrackingController, AppUserDetailsTest

### Community 33 - "TS App Config"

Cohesion: 0.09
Nodes (21): compilerOptions, allowImportingTsExtensions, erasableSyntaxOnly, jsx, lib, module, moduleDetection,
moduleResolution (+13 more)

### Community 35 - "Frontend API Client"

Cohesion: 0.14
Nodes (12): apiDownload(), apiRequest(), apiUpload(), extractMessage(), fetchOrThrow(), Method, notifyUnauthorized(),
exportReport() (+4 more)

### Community 36 - "React Panels & Dialogs"

Cohesion: 0.27
Nodes (13): EntryStatusBadge(), tones, statusOptions, TeamPanel(), ProjectDto, TimeEntryDto, TimeEntryStatus, UserDto
(+5 more)

### Community 37 - "Account Activation Requests"

Cohesion: 0.18
Nodes (5): ActivateAccountRequest, ResendActivationRequest, Activate, IssueToken, Resend

### Community 38 - "Password Change & Reset"

Cohesion: 0.16
Nodes (6): ChangePasswordRequest, ResetPasswordRequest, ChangePassword, ResetPassword, UserTest, CompleteActivation

### Community 39 - "Backend Environment Variables"

Cohesion: 0.10
Nodes (20): environment, ACTIVATION_LOG_TOKEN, ACTIVATION_TOKEN_HOURS, DB_PASSWORD, DB_URL, DB_USERNAME, FRONTEND_URL,
JWT_EXPIRATION (+12 more)

### Community 40 - "TS Node Config"

Cohesion: 0.10
Nodes (19): compilerOptions, allowImportingTsExtensions, erasableSyntaxOnly, lib, module, moduleDetection,
moduleResolution, noEmit (+11 more)

### Community 43 - "TimeEntry Mapper"

Cohesion: 0.17
Nodes (3): TimeEntryDto, TimeEntryMapper, TimeEntryMapperTest

### Community 46 - "User Update & Bulk Import"

Cohesion: 0.21
Nodes (3): UpdateUserRequest, BulkImportUsers, UpdateUser

### Community 47 - "Report Generation Tests"

Cohesion: 0.21
Nodes (3): ReportApplicationServiceTest, GeneratePdfReport, GenerateXlsxReport

### Community 49 - "Project Entity & Repository"

Cohesion: 0.22
Nodes (3): Project, ProjectRepository, ApprovalIT

### Community 51 - "E2E Environment Config"

Cohesion: 0.12
Nodes (16): env, ACTIVATION_LOG_TOKEN, DB_PASSWORD, DB_URL, DB_USERNAME, E2E_API_URL, E2E_BASE_URL, E2E_MAILDEV_URL (+8
more)

### Community 52 - "Password Reset Token"

Cohesion: 0.14
Nodes (3): PasswordResetToken, PasswordResetTokenTest, IsExpired

### Community 53 - "User Presence & Details"

Cohesion: 0.21
Nodes (6): UserPresenceService, UserRepository, UserDetailsServiceImpl, UserPresenceServiceTest,
UserDetailsServiceImplTest, LoadUserByUsername

### Community 56 - "JWT Provider Tests"

Cohesion: 0.14
Nodes (4): JwtTokenProviderTest, GenerateAndParseToken, ValidateSecret, ValidateToken

### Community 58 - "Login Flow & Tests"

Cohesion: 0.24
Nodes (3): LoginRequest, Login, AuthIT

### Community 61 - "Hibernate & Flyway Config"

Cohesion: 0.15
Nodes (13): default-schema, enabled, locations, schemas, ddl-auto, format_sql, hibernate, properties (+5 more)

### Community 64 - "Docker Compose Build"

Cohesion: 0.17
Nodes (13): VITE_API_BASE_URL, build, container_name, depends_on, ports, restart, args, context (+5 more)

### Community 66 - "Approval UI Logic"

Cohesion: 0.20
Nodes (7): approvalMessage(), ApprovalsPanel(), load(), send(), switchStatus(), Props, ReasonDialog()

### Community 67 - "CI Workflow Config"

Cohesion: 0.20
Nodes (7): runs-on, needs, runs-on, jobs, backend, docker, name

### Community 68 - "JWT & Activation Config"

Cohesion: 0.18
Nodes (11): expiration-hours, log-token, app, activation, frontend, jwt, password-reset, url (+3 more)

### Community 69 - "Actuator Management Config"

Cohesion: 0.18
Nodes (11): health, web, include, mail, show-details, enabled, management, endpoint (+3 more)

### Community 70 - "SMTP Mail Config"

Cohesion: 0.18
Nodes (11): host, password, port, properties, smtp, username, mail, auth (+3 more)

### Community 71 - "Postgres Container"

Cohesion: 0.18
Nodes (11): PGDATABASE, PGHOST, PGPASSWORD, PGUSER, command, container_name, environment, image (+3 more)

### Community 72 - "Account Activation UI"

Cohesion: 0.24
Nodes (7): AccountActivationScreen(), submit(), Props, ChangePasswordDialog(), submit(), ActivateAccountRequest,
validateNewPassword()

### Community 76 - "App Configuration YAML"

Cohesion: 0.20
Nodes (9): com.imputar, org.flywaydb, org.springframework.security, logging, level, server, port, servlet (+1 more)

### Community 77 - "Postgres Docker Service"

Cohesion: 0.20
Nodes (10): POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER, container_name, environment, image, ports, restart (+2 more)

### Community 78 - "Password Recovery UI"

Cohesion: 0.20
Nodes (4): Props, ForgotPasswordRequest, ResetPasswordRequest, react

### Community 81 - "Docker Compose Services"

Cohesion: 0.22
Nodes (8): container_name, image, ports, restart, services, maildev, volumes, postgres_data

### Community 82 - "CI Workflow Steps"

Cohesion: 0.39
Nodes (9): steps, steps, steps, steps, if, name, run, uses (+1 more)

### Community 84 - "Docker Compose Backend/Frontend"

Cohesion: 0.25
Nodes (8): condition, backend, container_name, depends_on, ports, restart, depends_on, frontend

### Community 85 - "Docker Healthchecks"

Cohesion: 0.50
Nodes (8): healthcheck, healthcheck, interval, retries, start_period, test, timeout, healthcheck

### Community 86 - "E2E CI Job"

Cohesion: 0.25
Nodes (8): needs, runs-on, services, timeout-minutes, e2e, image, ports, maildev

### Community 87 - "Postgres CI Service"

Cohesion: 0.25
Nodes (8): POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER, env, image, options, ports, postgres

### Community 88 - "CI Setup Steps"

Cohesion: 0.25
Nodes (8): with, cache, cache-dependency-path, distribution, java-version, name, node-version, path

### Community 89 - "Hierarchy Service Tests"

Cohesion: 0.48
Nodes (3): HierarchyApplicationServiceTest, DeleteLink, ReadOperations

### Community 93 - "API Response Tests"

Cohesion: 0.33
Nodes (3): ApiResponseTest, Error, Ok

### Community 97 - "Frontend CI Job"

Cohesion: 0.40
Nodes (5): run, defaults, runs-on, frontend, working-directory

### Community 99 - "Corporate Email Restrictions"

Cohesion: 0.50
Nodes (4): smtp, corporate-domain, from-email, restrict-to-corporate-domain

### Community 100 - "Datasource Config"

Cohesion: 0.50
Nodes (4): password, url, username, datasource

### Community 101 - "Multipart Upload Config"

Cohesion: 0.50
Nodes (4): max-file-size, max-request-size, multipart, servlet

### Community 104 - "CI Triggers"

Cohesion: 0.50
Nodes (4): on, pull_request, push, branches

## Knowledge Gaps

- **58 isolated node(s):** `ADMIN`, `USER`, `LOGIN`, `LOGOUT`, `PASSWORD_CHANGE` (+53 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 464 node(s) total
  have ≤1 connection when file, concept and rationale nodes are included.)
- **51 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions

_Questions this graph is uniquely positioned to answer:_

- **Why does `User` connect `User Entity & Queries` to `User Creation & Role Tests`, `Time-tracking DTOs`,
  `Backend Unit Test Suite`, `System Roles & Integration Tests`, `JPA Domain Entities`, `Auth & Email Services`,
  `User Account Service`, `Hierarchy Service`, `Audit Integration Tests`, `JPA Repositories`, `User Service Tests`,
  `Auth Recovery Integration Tests`, `API Response DTOs`, `Spring UserDetails`, `Account Activation Token`,
  `Account Activation Requests`, `Password Change & Reset`, `Service Layer Wiring`, `Integration Test Base`,
  `User Update & Bulk Import`, `Report Generation Tests`, `Password Reset Token`, `User Presence & Details`,
  `Hierarchy History`, `Time Entry Validation Tests`, `Login Flow & Tests`, `Time Entry Concurrency Tests`,
  `Time Entry Mutation Tests`, `Report Test Utilities`, `Activation Email Dispatch`, `Schema & Health Tests`,
  `Hierarchy Service Tests`, `Hierarchy Integration Tests`, `Token Lifecycle`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._
- **What connects `ADMIN`, `USER`, `LOGIN` to the rest of the system?**
  _58 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `User Creation & Role Tests` be split into smaller, more focused modules?**
  _Cohesion score 0.0430622009569378 - nodes in this community are weakly interconnected._
- **Why does `AuditEventType` connect `Audit Event Types` to `Time Tracking Service`, `Time-tracking DTOs`,
  `Auth & Email Services`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Should `Frontend Dependencies & ESLint` be split into smaller, more focused modules?**
  _Cohesion score 0.053109713487071976 - nodes in this community are weakly interconnected._
- **Why does `TimeEntry` connect `TimeEntry Domain Model` to `Time-tracking DTOs`, `Backend Unit Test Suite`,
  `Time-entry Approvals Model`, `Time Tracking Service`, `TimeEntry Mapper`, `Report Test Utilities`,
  `JPA Domain Entities`, `Integration Test Base`, `Report Generation Tests`, `PDF/XLSX Report Service`,
  `Schema & Health Tests`, `Audit Integration Tests`, `JPA Repositories`, `Report Generator`,
  `Time Entry Concurrency Tests`, `API Response DTOs`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `Test Coverage & Quality Policy` be split into smaller, more focused modules?**
  _Cohesion score 0.07632850241545894 - nodes in this community are weakly interconnected._