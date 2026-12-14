# PharmaStock — Instructions & Engineering Rules

## 1. Business Context (Small Pharmacy)
Management application for a small pharmacy:
- **Catalog & Inventory Management:** Track medications (name, dosage, form, price, quantity, minimum alert threshold).
- **Batch & Expiration Management:** Track batches and expiration dates; block or alert on expired or near-expiry products.
- **Sales & Dispensing:** Process sales with real-time stock verification and prescription requirement checks.
- **Simple Reporting:** Out-of-stock / low-stock alerts, near-expiry items, and daily revenue.

## 2. Tech Stack & Project Structure
- **Runtime / Language:** Java, Spring boot, PostgreSQL
- **Testing:** Junit5, Mockito, Cucumber, Testcontainers

## 3. Exception
Create a commons exception classes for the shared behavior of the application. The exception classes use the lombok annotation of StandardException to generate the boilerplate code for the exception class.

## 3. Commands (Update as initialized)
- Install dependencies: `mvn install`
- Run unit tests: `mvn test`
- Run integration tests: `mvn integration-test`
- Run full test suite: `mvn verify`
- Typecheck & Lint: `mvn compile`
- Start dev server / CLI: `mvn spring-boot:run`

## 4. Strict Development & Domain Rules
- **Zero Regression:** Before marking any task complete, the entire test suite (`unit` + `integration`) and typechecker must pass.
- **Critical Pharmacy Business Rules:**
    - Medication stock quantity can never be negative.
    - Expired batches (`expiryDate < today`) cannot be sold or dispensed.
    - **FEFO (First Expired, First Out):** When dispensing medication across multiple batches, always deduct stock from the valid batch with the earliest expiration date first.
    - **Low Stock Alert:** Whenever `quantity <= minThreshold`, the medication must be flagged in low-stock alerts.
    - **Prescription Enforcement:** Medications flagged as `requiresPrescription: true` cannot be dispensed without a recorded prescription reference/validation.
    - **Auditability:** Never hard-delete completed sales or stock movements; preserve an immutable audit trail (use cancellations/refunds instead).
- **Clean Code:** Short, single-responsibility functions, strict TypeScript typing (no `any`), and explicit domain errors (never use empty `catch` blocks).
- **Spec-First Rule:** No feature implementation may start without an approved spec file at `docs/specs/<feature-slug>.md`.

## 5. Mandatory Multi-Agent Pipeline
For every new feature, strictly follow this sequential workflow:
1. **`business-definition-agent` (Requirements):** Drafts `docs/specs/<feature-slug>.md` (business need, pharmacy rules, edge/error cases, acceptance criteria).
2. **`developer-agent` (Implementation):** Implements the feature strictly according to the spec inside `src/`.
3. **`test-agent` (QA & Verification):** Writes and runs unit tests (`tests/unit/`) and integration tests (`tests/integration/`), verifying zero regression. If any bug is found, hands back to `developer-agent`.
4. **`validator-agent` (Audit & Git):** Audits the code, test coverage, and `git diff`. If everything passes, creates branch `feature/<ticket-number>-<feature-slug>`, commits using Conventional Commits (`feat:`, `fix:`, `test:`), and pushes to GitHub.

## 6. Code & Git Conventions
- **Dates & Currency:** 
  - Store all dates in ISO format (`YYYY-MM-DD` for expiry dates, UTC timestamps for sales). 
  - Store monetary values as integer cents (e.g., `1250` for `12.50`) to avoid floating-point rounding bugs.
- **Git Safety:** 
  - Create feature branch for each new development task
  - Never commit directly to `main`. 
  - Never force-push or skip pre-commit hooks.

## 7. Documentation
For each feature or fix, maintain DOC.md and add what the change is about with a feature slug and small description of 1-3 phrases as bullet points.