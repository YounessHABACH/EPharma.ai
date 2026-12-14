# Change log

## `reception-medicament` (YH-001)

- `POST /api/v1/receipts` records the receipt of one batch: it creates the medication and batch if they are new, otherwise adds the quantity to the existing batch. A medication is identified by its name, dosage and form (e.g. tablet or syrup), ignoring letter case and surrounding spaces. Each accepted receipt leaves a stock movement.
- Expired batches, invalid fields and contradictions with recorded data (expiration date, prescription flag) are refused without changing any data. `unitPrice` is in integer cents (`1250` for 12.50).
- The database schema is now managed by Flyway. Set `PHARMACY_TIME_ZONE` (e.g. `Africa/Casablanca`) to define "today" for expiry checks; the system zone is used otherwise.
