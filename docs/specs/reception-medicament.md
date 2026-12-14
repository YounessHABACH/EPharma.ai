# Medication receipt (`reception-medicament`)

**Ticket number:** YH-001

**Status:** COMPLETED

Items marked *(assumes Qn)* follow the recommended answer to an open question. They are not decided, and change if the user answers differently.

## Business need

When a delivery arrives, the pharmacist needs to record each batch received so that stock levels, expiry dates and alert thresholds are accurate. Expired goods and invalid quantities must be refused at entry, and a second delivery of a known batch must increase its stock rather than create a duplicate.

## Scope

**Included**

- Recording the receipt of one batch at a time, with: name, dosage, form, batch number, expiration date, quantity, minimum alert threshold, unit price, and whether a prescription is required.
- Creating the medication if it is not known yet, and the batch if it is new for that medication.
- Adding the quantity to the existing batch when the same medication and batch number already exist.
- Rejecting invalid receipts without changing any data.

**Not included**

- User interface: this feature is an API only.
- Authentication and roles (see Q8).
- Listing, searching, editing or deleting medications and batches.
- Sales, dispensing and FEFO deduction.
- Displaying low-stock or near-expiry alerts.
- Receiving several batches in one request, file import, barcode scanning.
- Suppliers, purchase orders and delivery notes.

## Pharmacy rules

| Rule from `CLAUDE.md` | How it applies here |
|---|---|
| Stock can never be negative | A receipt only adds stock, and its quantity must be greater than 0. |
| Expired means `expiryDate < today` | Such a receipt is rejected. A batch expiring today is not expired, so it is accepted. The time zone that defines "today" is Q6. |
| FEFO | Not executed here. Stock and expiry date are kept per batch so that dispensing can apply it later. |
| Low stock when `quantity <= minThreshold` | The threshold is recorded here. Raising the alert belongs to another feature. |
| Prescription enforcement | The flag is recorded here. Enforcement happens at dispensing. |
| Auditability | Stock movements are never hard-deleted. Whether a receipt creates a movement record is Q5. |
| Dates in ISO format | The expiration date is exchanged as `YYYY-MM-DD`. |
| Money as integer cents | Applies to the unit price, but conflicts with the user's global conventions: see Q4. |
| Spec first | No implementation starts until the user approves this spec. |

## Data and API

### Receipt information

All fields are mandatory.

| Field | Meaning | Constraint |
|---|---|---|
| `name` | Medication name | Not blank |
| `dosage` | Strength as free text, e.g. `500 mg` | Not blank |
| `form` | Pharmaceutical form, e.g. `tablet` | Not blank |
| `batchNumber` | Manufacturer's batch number | Not blank |
| `expiryDate` | Expiration date | Valid `YYYY-MM-DD` date, today or later |
| `quantity` | Units received (unit: Q9) | Whole number greater than 0 |
| `minThreshold` | Minimum alert threshold | Whole number, 0 or more *(assumes Q7)* |
| `unitPrice` | Price of one unit (selling or purchase: Q9) | Greater than 0 *(assumes Q7)*; format: Q4 |
| `requiresPrescription` | Prescription needed to dispense | `true` or `false`, stated explicitly |

### Information kept

- **Medication:** name, dosage, form, minimum threshold, unit price, prescription flag *(assumes Q3)*.
- **Batch:** its medication, batch number, expiration date, current quantity. A batch number is unique within a medication, not across medications.
- **Stock movement** *(assumes Q5)*: the batch, the quantity received and the UTC time of receipt.

### Endpoint

`POST /api/v1/receipts` records one receipt. The resource name is a proposal.

| Outcome | Status |
|---|---|
| New batch created | `201` |
| Quantity added to an existing batch | `200` |
| Invalid or missing field | `400`, naming each field at fault |
| Conflict with recorded data | `409`, naming each conflicting field |

Fields are validated first: a receipt that is both invalid and in conflict gets `400`.

A successful response returns the medication and batch information, including the batch's resulting quantity.

## Edge and error cases

Every rejection leaves medications, batches and stock unchanged.

| # | Case | Expected result |
|---|---|---|
| E1 | Expiration date before today | Rejected, `400` |
| E2 | Expiration date is today | Accepted |
| E3 | Quantity is 0 or negative | Rejected, `400` |
| E4 | Quantity is not a whole number | Rejected, `400` |
| E5 | A field is missing, or a text field is blank | Rejected, `400` |
| E6 | Expiration date is malformed or impossible, e.g. `2027-02-30` | Rejected, `400` |
| E7 | Several fields are invalid | Rejected, `400`, listing all of them |
| E8 | Negative threshold, or price of 0 or less | Rejected, `400` *(assumes Q7)* |
| E9 | Known medication, new batch number | New batch on the same medication; other batches unchanged |
| E10 | Same batch number, different medication | Separate batch; the other medication is unchanged |
| E11 | Same name, different dosage or different form | Separate medication |
| E12 | Name, dosage, form or batch number differs only by letter case or surrounding spaces | Treated as the same |
| E13 | Known batch, different expiration date | Rejected, `409` *(assumes Q2)* |
| E14 | Known medication, different prescription flag | Rejected, `409` *(assumes Q3)* |
| E15 | Known medication, different price or threshold | Accepted; the new values replace the old ones *(assumes Q3)* |
| E16 | Known batch whose current stock is 0 | Quantity added to that batch |
| E17 | Two receipts for the same batch at the same time, whether or not the batch already exists | Both quantities counted, one medication and one batch only |
| E18 | Resulting quantity exceeds the maximum the system can store | Rejected, `400`; stock never wraps or becomes negative |
| E19 | The same receipt is submitted twice | Both are counted *(assumes Q10)* |

## Acceptance criteria

**AC-1: Receive a new medication**
- Given no medication "Doliprane" "500 mg" "tablet" exists
- When the pharmacist submits a valid receipt for it with batch "L001" and quantity 100
- Then the response is `201`, and the medication and one batch "L001" with quantity 100 exist with all submitted values

**AC-2: Receive a new batch of a known medication**
- Given "Doliprane" "500 mg" "tablet" exists with batch "L001" at quantity 100
- When a valid receipt is submitted for batch "L002" with quantity 50
- Then the response is `201`, "L002" has quantity 50, "L001" still has 100, and there is still one medication

**AC-3: Add stock to an existing batch**
- Given "Doliprane" "500 mg" "tablet" exists with batch "L001" at quantity 100
- When a receipt with the same details is submitted for batch "L001" with quantity 40
- Then the response is `200`, "L001" has quantity 140, and no additional medication or batch exists
- And if "L001" had been at quantity 0, it would have quantity 40

**AC-4: Reject an expired batch**
- Given today is 2026-12-14
- When an otherwise valid receipt is submitted with expiration date 2026-12-13
- Then the response is `400` naming `expiryDate`, and nothing is recorded

**AC-5: Accept a batch expiring today**
- Given today is 2026-12-14
- When an otherwise valid receipt is submitted with expiration date 2026-12-14
- Then the receipt is accepted

**AC-6: Reject a non-positive quantity**
- Given batch "L001" exists at quantity 100
- When a receipt for "L001" is submitted with quantity 0, then another with quantity -5
- Then each response is `400` naming `quantity`, and "L001" still has quantity 100

**AC-7: Reject missing or malformed fields**
- Given any stock state
- When a receipt is submitted with one or more fields missing, blank or malformed (cases E4 to E7)
- Then the response is `400` naming every field at fault, and nothing is recorded

**AC-8: Same batch number on another medication**
- Given "Doliprane" "500 mg" "tablet" has batch "L001" at quantity 100
- When a valid receipt is submitted for "Amoxicilline" "1 g" "tablet" with batch "L001" and quantity 30
- Then a separate batch is created with quantity 30, and the "Doliprane" batch still has 100

**AC-9: Concurrent receipts of the same batch**
- Given batch "L001" exists at quantity 100
- When two valid receipts for "L001", of 10 and 20, are submitted at the same time
- Then both succeed, and the single batch "L001" has quantity 130
- And if neither the medication nor the batch existed beforehand, both succeed and leave one medication with one batch at quantity 30

**AC-10: Match the same medication and batch**
- Given "Doliprane" "500 mg" "tablet" exists with batch "L001" at quantity 100
- When a receipt is submitted for " doliprane " "500 MG" "Tablet", batch "l001", quantity 10, with the other details unchanged
- Then "L001" has quantity 110 and no duplicate is created
- And a receipt for "Doliprane" "1 g" "tablet" creates a separate medication
- And a receipt for "Doliprane" "500 mg" "syrup" creates a separate medication, even with batch "L001"

**AC-11: Reject a conflicting expiration date** *(assumes Q2)*
- Given batch "L001" exists with expiration date 2027-06-30 and quantity 100
- When an otherwise valid receipt for "L001" is submitted with expiration date 2027-09-30
- Then the response is `409` naming `expiryDate`, and the batch is unchanged

**AC-12: Reject a conflicting prescription flag** *(assumes Q3)*
- Given a medication is recorded as requiring a prescription
- When an otherwise valid receipt for it, on a known or new batch, states that none is required
- Then the response is `409` naming `requiresPrescription`, and nothing changes
- And the same happens when the medication is recorded as not requiring one and the receipt states that it does

**AC-13: Update price and threshold** *(assumes Q3)*
- Given a medication has unit price 12.50 and threshold 10
- When a valid receipt for it, on a known or new batch, carries unit price 13.00 and threshold 15
- Then the receipt is accepted, and the medication has unit price 13.00 and threshold 15

**AC-14: Record the stock movement** *(assumes Q5)*
- Given batch "L001" exists at quantity 100
- When a receipt of 40 is accepted for it
- Then one movement is recorded with the batch, quantity 40 and the UTC time of receipt
- And a receipt that creates a new batch also records one movement, with the quantity received
- And a rejected receipt records no movement

**AC-15: Reject an invalid price or threshold** *(assumes Q7)*
- Given any stock state
- When a receipt is submitted with unit price 0 or less, or threshold below 0
- Then the response is `400` naming the field at fault, and nothing is recorded
- And a threshold of 0 is accepted

**AC-16: Reject a quantity that exceeds the storable maximum**
- Given batch "L001" is at the largest quantity the system can store
- When an otherwise valid receipt for "L001" is submitted with quantity 1
- Then the response is `400` naming `quantity`, and the batch is unchanged

## Open questions

**Q1. What identifies "the same medication"?** *(decided)*
Decided by the user: name, dosage and form together, so a tablet and a syrup are separate medications. Letter case and surrounding spaces are ignored; batch numbers are compared the same way.

**Q2. What if a known batch is received with a different expiration date?**
Recommended: reject it. A manufacturer's batch normally has one expiration date, so a difference suggests a typing error, and a wrong date would undermine the expiry and FEFO rules.

**Q3. Do price, threshold and prescription flag belong to the medication or to each batch, and what if a receipt carries different values?**
Recommended: they belong to the medication. A different price or threshold replaces the recorded one, for all batches. A different prescription flag is rejected, because changing it by mistake could allow dispensing without a prescription. Consequence: a genuine flag change needs a separate feature.

**Q4. How are monetary amounts represented?**
`CLAUDE.md` requires integer cents (`1250` for 12.50); the user's global conventions require `BigDecimal`. The choice affects storage and the API format.
Recommended: follow `CLAUDE.md`, as the project-specific rule, or update it if `BigDecimal` is preferred. Amounts are in a single currency either way.

**Q5. Should each receipt also be kept as a stock movement record?**
Recommended: yes. `CLAUDE.md` requires an immutable trail of stock movements, and adding to a batch's quantity otherwise loses the history of deliveries.

**Q6. Which time zone defines "today"?**
Recommended: the pharmacy's local time zone, set in configuration. Please confirm the zone.

**Q7. Which limits apply to price and threshold?**
The request gives none. Recommended: price greater than 0, threshold 0 or more.

**Q8. Can this ship without access control?**
The request names the pharmacist, but the project has no authentication, so anyone who can reach the API could record a receipt.
Recommended: accept this for now, keep the application off public networks, and handle authentication as its own feature.

**Q9. What does one unit of quantity represent, and is the unit price a selling or a purchase price?**
Recommended: one unit is one sellable package (a box or bottle), and the price is its selling price.

**Q10. Should an accidental double submission be detected?**
It looks identical to a genuine second delivery of the same batch.
Recommended: no detection in this version; both are counted. Consequence: a mistaken duplicate inflates stock, and there is no correction feature yet.
