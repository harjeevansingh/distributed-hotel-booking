# Hotel Booking System

A REST backend for a hotel booking marketplace, built incrementally in reviewed slices as an
SDE-3 machine-coding assignment. Owners register properties, properties are split into bookable
room types, guests discover availability, book rooms, pay for them, and cancel with a refund
where the policy allows.

- **Base package:** `com.rupeek.hotelbooking`
- **Base URL:** `http://localhost:8080`
- **Language level:** Java 17
- **Framework:** Spring Boot 4.2.0

---

## Project Overview

The application covers the full booking lifecycle end to end:

| Capability | Status |
|---|---|
| Owner registration | REST |
| Property onboarding (create / update / activate / deactivate) | REST |
| Room type onboarding (create / update / activate / deactivate) | REST |
| Property discovery with availability and guest-count filtering | REST |
| Booking creation with inventory locking | REST |
| Payment processing (card / UPI / wallet) | REST |
| Cancellation with policy-driven refunds | REST |

Money is always `BigDecimal`-backed (`Money`), never `double`/`float`. Inventory is reserved at
`PENDING_PAYMENT` and released automatically when a payment fails or a booking is cancelled.

### Technology stack

| Concern | Choice |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 4.2.0 (Spring Web MVC) |
| Build | Maven (`./mvnw` wrapper) |
| Persistence | Spring Data JPA over Hibernate ORM |
| Database | H2 (file-backed, `ddl-auto=update`) |
| Validation | Jakarta Bean Validation (`spring-boot-starter-validation`) |
| Boilerplate | Lombok (`@Getter` only — no `@Data`, no `@Builder`) |
| API docs | SpringDoc OpenAPI 3.2.1 (`/swagger-ui/index.html`, `/v3/api-docs`) |
| Testing | JUnit 5 + Mockito + `MockMvc` |

---

## Prerequisites and Setup

### Prerequisites

- **JDK 17 or newer** (`java -version`). The project compiles with `--release 17`.
- **No local Maven installation required** — the Maven wrapper (`./mvnw`) downloads its own.

### Run the test suite

```bash
cd hotel-booking
./mvnw clean test
```

### Start the application

```bash
cd hotel-booking
./mvnw spring-boot:run
```

The application starts on **http://localhost:8080**. The ready line is
`Started HotelBookingApplication`.

### Database

- **File-backed H2**, so data survives restarts:
  `jdbc:h2:file:./data/hotelbooking;AUTO_SERVER=TRUE` (the `./data` directory is git-ignored).
- **Schema** is generated and updated from the entity mapping at startup
  (`spring.jpa.hibernate.ddl-auto=update`); there is no migration tool, so schema evolution is
  currently implicit. Tables: `owners`, `properties`, `property_amenities`, `room_types`,
  `room_type_amenities`, `bookings`, `payments`.
- **JPA auditing** populates `created_at` / `updated_at` on all entities.
- SQL is logged (`spring.jpa.show-sql=true`, formatted).

### H2 console

Enabled at **http://localhost:8080/h2-console**:

| Field | Value |
|---|---|
| JDBC URL | `jdbc:h2:file:./data/hotelbooking;AUTO_SERVER=TRUE` |
| User Name | `sa` |
| Password | *(empty)* |

### API documentation

SpringDoc is enabled with its defaults:

- Swagger UI: **http://localhost:8080/swagger-ui/index.html**
- OpenAPI JSON: **http://localhost:8080/v3/api-docs**

All 13 endpoints below are discovered and listed by Swagger UI.

---

## Architecture and Design

### Package structure

Feature-per-aggregate packages; shared vocabulary under `domain.common`, persistence plumbing
under `common.persistence`, web error handling under `common.web`.

```text
com.rupeek.hotelbooking
├── HotelBookingApplication              # Spring Boot entry point
├── domain/common                        # Value objects and enums (plain Java records/enums)
│   ├── Money.java  Location.java  Amenity.java
│   └── BookingStatus.java  PaymentStatus.java  PaymentMethod.java
├── common
│   ├── persistence                      # BaseEntity, AuditableEntity, JpaAuditingConfig
│   ├── time                             # ClockConfig — injectable Clock for time-dependent rules
│   └── web                              # ApiError, ApiExceptionHandler (@RestControllerAdvice)
├── owner                                # Owner entity, repository, service, exception
├── property                             # Property entity + service + REST controller + DTOs
├── roomtype                             # RoomType entity + service + REST controller + DTOs
├── availability                         # AvailabilityService (single availability calculation)
├── discovery                            # PropertyDiscoveryService, DiscoveryController + page/view DTOs
├── booking                              # Booking entity, repository, service, controller, DTOs
├── payment                              # Payment, PaymentService, processor SPI + 3 mocks, controller
└── cancellation                         # policy/, refund/ SPIs + CancellationService + controller
```

Two boundaries are deliberate. The `domain.common` types are plain records and enums carrying no
Spring or JPA annotations of their own — the persistence mapping for them is declared on the entity
fields that embed them (`@Embedded` / `@AttributeOverride` for `Money` and `Location`,
`@ElementCollection` for the amenity sets, all in `property`, `roomtype`, `booking` and `payment`).
The web layer likewise speaks its own request/response DTOs rather than exposing entities.

### Design decisions

**RoomType quantity-based inventory.** A `RoomType` carries `totalRooms` — the maximum number of
that room type that may be sold *per night* — rather than modelling individual physical rooms.
This keeps inventory a single integer that can be compared and locked, and means a booking only
has to record how many rooms of a type it consumes. `totalRooms` is the sellable ceiling, not a
physical count: reducing it never invalidates bookings already made.

**One room type, many rooms.** A `Booking` references exactly one `RoomType` together with
`numberOfRooms`, instead of one booking per room. A group staying in three identical rooms is a
single booking, so a single payment, refund and cancellation covers the whole stay. Multi-room-type
stays would be several bookings.

**Check-out is exclusive.** A stay covers `[checkInDate, checkOutDate)`, so the number of nights is
`checkOut - checkIn` and the last night billed is the night before check-out. This matches how hotel
stays actually work (you do not occupy the room on your departure night) and avoids the
off-by-one that inclusive ranges invite. Two bookings for the same room type are considered
overlapping when
`existing.checkIn < requested.checkOut AND existing.checkOut > requested.checkIn`.

**Inventory is reserved at `PENDING_PAYMENT`.** A booking consumes inventory as soon as it is
created, before any money moves, so two guests cannot hold the same room while both are paying.
This makes `PENDING_PAYMENT` and `CONFIRMED` the two inventory-consuming states; `PAYMENT_FAILED`
and `CANCELLED` release their rooms through the same availability calculation.

**Pessimistic locking protects the booking path.** `BookingService.createBooking` takes a
`PESSIMISTIC_WRITE` row lock on the room type (`RoomTypeRepository.findByIdForUpdate`) and holds it
for the whole transaction, covering the availability read and the booking save. Without it, two
concurrent requests could both read "1 room available" and both save. Locking the room type — not
the booking table — also serialises only against competing bookings of the *same* room type.
`PaymentService` and `CancellationService` take the equivalent lock on the *booking* row so
concurrent payment/cancellation attempts settle one at a time.

**Availability is a peak-per-night calculation, never a sum.** A booking occupies its rooms on
every night of its stay, so the binding constraint is the busiest single night:
`availableRooms = totalRooms − maximumNightlyOccupancy(overlappingBookings)`, floored at zero
(`AvailabilityService`). Summing rooms across the whole date range would under-count availability
for a stay spanning a busy night. Inactive room types and inactive properties are simply not
sellable and report zero availability.

**Price is snapshotted at booking time.** `Booking` copies the room type's `pricePerNight` and
computes `totalAmount = pricePerNight × numberOfRooms × numberOfNights` at creation. Later price
changes cannot alter an existing booking's amount. Payment then copies `Booking.totalAmount` —
the API can never supply an amount.

**Booking and payment state transitions live on the entities.** `Booking` exposes
`confirm()`, `markPaymentFailed()` and `cancel()`; `Payment` exposes `markSucceeded()`,
`markFailed()` and `recordRefund()`. Each transition rejects an illegal source state with
`IllegalStateException`, so an entity can never be moved into a state it could not legitimately
reach (a failed payment can never confirm a booking, a cancelled booking can never be re-activated).

**Payment processor abstraction.** `PaymentProcessor` is a one-method SPI resolved by
`PaymentProcessorRegistry` from the `PaymentMethod`; `CardPaymentProcessor`,
`UpiPaymentProcessor` and `WalletPaymentProcessor` are deterministic mock implementations that
return a reference derived from the method and booking id. The abstraction exists so adding a real
gateway is a new implementation, not a change to `PaymentService` — the service only knows
"process this amount, tell me if it succeeded".

**At most one payment per booking**, enforced in `PaymentService` and by a unique constraint
(`uk_payments_booking`) on `payments.booking_id`. A failed payment is terminal: retrying means a
new booking. The unique constraint alone would not be enough — it rejects duplicate *rows* but
would let two concurrent requests both invoke the processor, which is why the booking row is locked
first.

**Pluggable cancellation policy and refund processor.** `CancellationPolicy.refundFor(booking,
paidAmount)` decides the amount and `RefundProcessor.refund(payment, amount)` performs it. The
default policy refunds nothing for a `PENDING_PAYMENT` booking, refunds in full for a `CONFIRMED`
booking cancelled more than 24 hours before check-in, and refunds nothing inside that window;
`PAYMENT_FAILED` and `CANCELLED` bookings are rejected. The 24-hour rule reads a `Clock` (not
`LocalDate.now()`), so it is deterministic and testable. A confirmed booking is only cancelled
after the refund succeeds — if the refund fails, the booking stays confirmed. Refund amounts are
always computed server-side and never accepted from the client.

**Two-layer validation.** Domain objects validate in their constructors (fail-fast, authoritative —
they must hold outside the API too), and request DTOs carry Jakarta Bean Validation annotations for
a clean 400 at the edge. Both are kept: annotations are the friendly error message, the domain is
the guarantee.

**Error responses are uniform.** `ApiExceptionHandler` maps exceptions to a single body shape,
`{"message": "...", "status": <code>}`, and never leaks stack traces or internal details: 404 for
not-found exceptions, 400 for validation and invalid arguments/dates, 409 for business conflicts
(insufficient inventory, inactive room type or property, duplicate room type, duplicate payment).

---

## API Reference

Every path below exists in the running application and is verified against
`/v3/api-docs`. All request bodies are JSON and are validated (`@Valid`).

### Error format

Errors raised by the application use one shape:

```json
{ "message": "Property not found with id: 22222222-2222-2222-2222-222222222222", "status": 404 }
```

> **Not every `400` comes from that handler.** A request that Spring rejects before it reaches the
> application — a malformed query-parameter conversion such as `checkIn=2027-13-45`, or an
> unparseable request body — returns Spring's default error body
> (`timestamp` / `status` / `error` / `path`) instead of the shape above.

| Code | Meaning | Examples |
|---|---|---|
| 400 | Invalid request body, invalid dates, guest count above capacity | `"name must not be blank"`, `"check-in date must be before check-out date"`, `"numberOfGuests must not exceed the 2 guest capacity of 1 room(s)"` |
| 404 | Referenced resource does not exist | `"Owner not found with id: …"`, `"Property not found with id: …"`, `"Room type not found with id: …"`, `"Booking not found with id: …"` |
| 409 | Business conflict | `"Only 3 room(s) available but 5 requested"`, `"Room type already exists with name: Deluxe for property: …"`, `"Booking is not awaiting payment: …"`, `"Booking cannot be cancelled from status CANCELLED"` |

> **`Money` in responses** is serialised as an object: `{"amount": 2500.00, "zero": false}`. The
> amount is the value; the `zero` flag is an incidental Jackson property derived from `Money`'s
> `isZero()` accessor. Requests take a plain number (`"pricePerNight": 2500.00`).

### 1. Owner

#### `POST /owners` — register an owner

```json
{
  "name": "Asha Rao",
  "email": "asha.rao@example.com",
  "phone": "+919000000001"
}
```

All three fields are required. `name` is ≤ 100 chars; `email` must look like an address (≤ 254 chars)
and is normalized to lower case; `phone` must be strict E.164 — a leading `+` and 1–15 digits, with
no spaces, hyphens or parentheses (`+91 90000 00001` is rejected, not rewritten).

**201 Created**:

```json
{
  "id": "11111111-1111-1111-1111-111111111111",
  "name": "Asha Rao",
  "email": "asha.rao@example.com",
  "phone": "+919000000001"
}
```

Errors: **400** invalid body (missing/blank/malformed field, non-E.164 phone); **409** the email is
already registered — emails are compared case-insensitively after normalization
(`"Owner already exists with email: asha.rao@example.com"`).

### 2. Property

#### `POST /owners/{ownerId}/properties` — create a property

Path variable: `ownerId` (the owning owner; the body does **not** carry it).

```json
{
  "name": "Sunrise Hotel",
  "description": "A quiet hotel near MG Road",
  "location": {
    "addressLine": "1 MG Road",
    "city": "Bengaluru",
    "state": "Karnataka",
    "country": "India",
    "postalCode": "560001"
  },
  "amenities": ["WIFI", "PARKING", "RESTAURANT"]
}
```

`name` is required (≤ 150 chars), `location` and all five of its fields are required,
`description` is optional (≤ 2000), `amenities` is optional.

**201 Created**:

```json
{
  "id": "d6a117ee-9c2e-461e-87e5-f0268c86c802",
  "ownerId": "11111111-1111-1111-1111-111111111111",
  "name": "Sunrise Hotel",
  "description": "A quiet hotel near MG Road",
  "location": { "addressLine": "1 MG Road", "city": "Bengaluru", "state": "Karnataka", "country": "India", "postalCode": "560001" },
  "amenities": ["WIFI", "PARKING", "RESTAURANT"],
  "status": "ACTIVE"
}
```

Errors: **404** unknown owner, **400** invalid body. New properties are `ACTIVE`.

#### `PUT /properties/{propertyId}` — update property details

Body: `name` (required), `description`, `location` (required), `amenities` — the owner and status
are not editable.

**200 OK** with the same response shape as create. Errors: **404**, **400**.

#### `PATCH /properties/{propertyId}/activate` · `PATCH /properties/{propertyId}/deactivate`

No body. **200 OK** with the updated property (`status` becomes `ACTIVE` / `INACTIVE`).
Errors: **404**. Deactivating a property makes all of its room types unsellable.

### 3. Room Type

#### `POST /properties/{propertyId}/room-types` — create a room type

Path variable: `propertyId` (the body does **not** carry it).

```json
{
  "name": "Deluxe",
  "description": "Spacious double room",
  "totalRooms": 3,
  "maxOccupancy": 2,
  "pricePerNight": 2500.00,
  "amenities": ["WIFI", "AIR_CONDITIONING"]
}
```

`name` (≤ 150), `totalRooms` (positive), `maxOccupancy` (positive) and `pricePerNight`
(≥ 0.01) are required; `description` (≤ 2000) and `amenities` are optional.

**201 Created**:

```json
{
  "id": "1b2e2615-2808-4bfd-b4d2-5c713d0fa3de",
  "propertyId": "d6a117ee-9c2e-461e-87e5-f0268c86c802",
  "name": "Deluxe",
  "description": "Spacious double room",
  "totalRooms": 3,
  "maxOccupancy": 2,
  "pricePerNight": { "amount": 2500.00, "zero": false },
  "amenities": ["WIFI", "AIR_CONDITIONING"],
  "status": "ACTIVE"
}
```

Errors: **404** unknown property, **400** invalid body, **409** a room type with that name already
exists for the property (names are compared case-insensitively within a property).

#### `PUT /room-types/{roomTypeId}` — update a room type

Body: `name`, `description`, `totalRooms`, `maxOccupancy`, `pricePerNight`, `amenities` — the
owning property and the status are not editable.

**200 OK** with the updated room type. Errors: **404**, **400**, **409** duplicate name.

#### `PATCH /room-types/{roomTypeId}/activate` · `PATCH /room-types/{roomTypeId}/deactivate`

No body. **200 OK** with the updated room type. Errors: **404**. An inactive room type reports zero
availability and cannot be booked.

### 4. Discovery

#### `GET /properties` — browse or search properties

All parameters are optional.

| Parameter | Type | Default | Meaning |
|---|---|---|---|
| `city` | string | — | Case-insensitive exact city match |
| `checkIn` | date (`yyyy-MM-dd`) | — | Stay start. Must be supplied with `checkOut` |
| `checkOut` | date (`yyyy-MM-dd`) | — | Stay end (exclusive). Must be after `checkIn` |
| `numberOfGuests` | int | — | Party size; room types must be able to host it |
| `page` | int ≥ 0 | `0` | Zero-based page number |
| `size` | int ≥ 1 | `10` | Page size (the service caps it at 100) |

General browsing:

```bash
curl "http://localhost:8080/properties?city=Delhi&page=0&size=10"
```

Availability search (both dates, with a party size):

```bash
curl "http://localhost:8080/properties?city=Delhi&checkIn=2027-01-10&checkOut=2027-01-12&numberOfGuests=4&page=0&size=10"
```

With neither dates nor `numberOfGuests`, this lists active properties that have at least one active
room type, claiming no inventory. With `numberOfGuests` but no dates it filters by **static room
capacity only** — a room type qualifies when it has enough rooms to host the party
(`numberOfGuests / maxOccupancy`, rounded up), which is a capacity check, **not** date-specific
availability, so no inventory is claimed and no booking is read. With both dates it returns only
properties having at least one room type with enough free rooms for the stay **and** capacity for
the party; the nested `roomTypes` are filtered the same way, so room types without availability
never appear. Properties without a qualifying room type are omitted entirely, and
`page`/`totalElements`/`totalPages` all describe the filtered result.

**200 OK**:

```json
{
  "content": [
    {
      "id": "21f7b3bb-a3d6-448e-bee7-4fca37755241",
      "name": "Sunrise Hotel",
      "description": "Delhi city centre",
      "location": {
        "addressLine": "1 MG Road",
        "city": "Delhi",
        "state": "Delhi",
        "country": "India",
        "postalCode": "110001"
      },
      "amenities": ["WIFI", "PARKING"],
      "roomTypes": [
        {
          "id": "79d2a320-8ae9-4674-a328-9a870fecff79",
          "name": "Deluxe",
          "description": "Double room",
          "maxOccupancy": 2,
          "pricePerNight": { "amount": 2000.00, "zero": false },
          "amenities": ["WIFI"]
        }
      ]
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

An empty result is a `200` with `"content": []` and `totalElements`/`totalPages` of `0`.
Nested room types deliberately omit `totalRooms`, which is a sellable ceiling rather than
date-specific inventory.

Errors: **400** — one date supplied without the other
(`"check-in and check-out dates must be supplied together"`), `checkOut` not after `checkIn`
(`"check-in date must be before check-out date"`), `numberOfGuests` not positive, negative `page`,
or non-positive `size`.

### 5. Booking

#### `POST /bookings` — create a booking

```json
{
  "roomTypeId": "1b2e2615-2808-4bfd-b4d2-5c713d0fa3de",
  "checkInDate": "2027-01-10",
  "checkOutDate": "2027-01-12",
  "numberOfRooms": 2,
  "numberOfGuests": 4
}
```

All five fields are required; `checkInDate` must be before `checkOutDate`; `numberOfRooms` and
`numberOfGuests` must be positive; guests must not exceed `maxOccupancy × numberOfRooms`.
`pricePerNight` and `totalAmount` are computed by the server.

**201 Created** (`totalAmount` = 2500.00 × 2 rooms × 2 nights):

```json
{
  "id": "fc9762b6-d421-4baa-b132-dee618ec7ead",
  "roomTypeId": "1b2e2615-2808-4bfd-b4d2-5c713d0fa3de",
  "checkInDate": "2027-01-10",
  "checkOutDate": "2027-01-12",
  "numberOfRooms": 2,
  "numberOfGuests": 4,
  "pricePerNight": { "amount": 2500.00, "zero": false },
  "totalAmount": { "amount": 10000.00, "zero": false },
  "status": "PENDING_PAYMENT"
}
```

Errors: **404** unknown room type; **400** invalid dates (`"check-in date must be before check-out
date"`) or guests above capacity; **409** room type or property inactive, or `"Only N room(s)
available but M requested"`. The room type row is locked for the whole transaction, so concurrent
requests for the last room cannot oversell it.

Booking state: `PENDING_PAYMENT` → `CONFIRMED` (payment succeeded) / `PAYMENT_FAILED` (payment
failed) / `CANCELLED` (cancelled). There is no read/update/delete booking endpoint.

### 6. Payment

#### `POST /payments` — pay for a booking

```json
{ "bookingId": "fc9762b6-d421-4baa-b132-dee618ec7ead", "paymentMethod": "CARD" }
```

`paymentMethod` is one of `CARD`, `UPI`, `WALLET`. **The amount is never accepted from the
client** — it is copied from the booking's `totalAmount`.

**201 Created**:

```json
{
  "id": "af411fd1-25ea-4c94-b411-c0cd17ddd9be",
  "bookingId": "fc9762b6-d421-4baa-b132-dee618ec7ead",
  "amount": { "amount": 10000.00, "zero": false },
  "method": "CARD",
  "status": "SUCCESS",
  "gatewayReference": "CARD-fc9762b6-d421-4baa-b132-dee618ec7ead"
}
```

On success the booking becomes `CONFIRMED`. Because the processors are deterministic mocks, a
`FAILED` payment (booking → `PAYMENT_FAILED`, inventory released) is only reachable through a
failing `PaymentProcessor` implementation; there is no API input that triggers it.

Errors: **404** unknown booking; **409** the booking is not `PENDING_PAYMENT`
(`"Booking is not awaiting payment: …"`) or a payment already exists for it. At most one payment
per booking.

### 7. Cancellation

#### `POST /bookings/{bookingId}/cancel` — cancel a booking

No request body. **200 OK**:

```json
{
  "bookingId": "fc9762b6-d421-4baa-b132-dee618ec7ead",
  "status": "CANCELLED",
  "refundAmount": { "amount": 10000.00, "zero": false },
  "refundReference": "REFUND-fc9762b6-d421-4baa-b132-dee618ec7ead"
}
```

Refund rules (default policy, `refundReference` is `null` when nothing is refunded):

| Booking status at cancellation | Refund |
|---|---|
| `PENDING_PAYMENT` | Full cancel, **zero refund** (nothing was paid) |
| `CONFIRMED`, more than 24 h before check-in | **100 %** of the payment amount |
| `CONFIRMED`, within 24 h of check-in | Zero refund |
| `PAYMENT_FAILED`, `CANCELLED` | **409** — cancellation rejected |

Errors: **404** unknown booking; **409** already cancelled, payment-failed, or the refund failed
(the booking then stays `CONFIRMED`). Cancelling releases the inventory. The booking row is locked
for the transaction, so a cancellation racing a payment cannot produce an invalid state.

---

## End-to-End Usage Example

Start the application (`./mvnw spring-boot:run`, on `http://localhost:8080`). IDs from earlier
responses are needed later, so the examples capture them with `jq`; running them unchanged therefore
requires **`jq`** installed (`brew install jq` on macOS). Without it, read the `id` out of each
response by hand and substitute it.

### Step 1 — Register an owner

```bash
OWNER_ID=$(curl -s -X POST http://localhost:8080/owners \
  -H 'Content-Type: application/json' \
  -d '{"name": "Asha Rao", "email": "asha.rao@example.com", "phone": "+919000000001"}' | jq -r .id)

echo "owner: $OWNER_ID"
```

`201 Created`. Posting the same email again returns **409** — emails are unique case-insensitively.

### Step 2 — Create a property for that owner

```bash
PROPERTY_ID=$(curl -s -X POST "http://localhost:8080/owners/$OWNER_ID/properties" \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "Sunrise Hotel",
    "description": "A quiet hotel near MG Road",
    "location": {
      "addressLine": "1 MG Road",
      "city": "Bengaluru",
      "state": "Karnataka",
      "country": "India",
      "postalCode": "560001"
    },
    "amenities": ["WIFI", "PARKING", "RESTAURANT"]
  }' | jq -r .id)

echo "property: $PROPERTY_ID"
```

`201 Created`; the property is `ACTIVE` immediately, so its room types can be booked.

### Step 3 — Create a room type in that property

Note the path carries the property, so the body does not.

```bash
ROOM_TYPE_ID=$(curl -s -X POST "http://localhost:8080/properties/$PROPERTY_ID/room-types" \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "Deluxe",
    "description": "Spacious double room",
    "totalRooms": 3,
    "maxOccupancy": 2,
    "pricePerNight": 2500.00,
    "amenities": ["WIFI", "AIR_CONDITIONING"]
  }' | jq -r .id)

echo "room type: $ROOM_TYPE_ID"
```

`201 Created` with `"totalRooms": 3` — three of these rooms are sellable per night.

### Step 4 — Discover available properties and room types

```bash
# general browsing (no dates, no inventory claimed)
curl -s "http://localhost:8080/properties?city=Bengaluru&page=0&size=10" | jq

# availability search for the stay booked in Step 5
curl -s "http://localhost:8080/properties?city=Bengaluru&checkIn=2027-01-10&checkOut=2027-01-12&numberOfGuests=4&page=0&size=10" | jq
```

The second call returns the property with only the room types that have enough free rooms for the
stay and the party: 4 guests ÷ `maxOccupancy` 2 needs 2 rooms, and the `Deluxe` room type created in
Step 3 has `totalRooms: 3`, so it qualifies. Re-run the same call after Step 5 and the property is
gone — 2 of the 3 rooms are now held, leaving 1 free but 2 required. Lowering the party to
`numberOfGuests=2` brings it back, because 2 guests need only one room. Date-less browsing
(`?city=Bengaluru`) keeps listing the property throughout, since it never claims inventory.

### Step 5 — Create a booking

```bash
BOOKING_ID=$(curl -s -X POST http://localhost:8080/bookings \
  -H 'Content-Type: application/json' \
  -d "{
    \"roomTypeId\": \"$ROOM_TYPE_ID\",
    \"checkInDate\": \"2027-01-10\",
    \"checkOutDate\": \"2027-01-12\",
    \"numberOfRooms\": 2,
    \"numberOfGuests\": 4
  }" | jq -r .id)

echo "booking: $BOOKING_ID"
```

`201 Created` with `"status": "PENDING_PAYMENT"`, `"pricePerNight": 2500.00` and
`"totalAmount": 10000.00` (2 rooms × 2 nights). The two rooms are now held for those nights.

### Step 6 — Pay for the booking

```bash
curl -s -X POST http://localhost:8080/payments \
  -H 'Content-Type: application/json' \
  -d "{\"bookingId\": \"$BOOKING_ID\", \"paymentMethod\": \"CARD\"}"
```

`201 Created` with `"status": "SUCCESS"` and
`"gatewayReference": "CARD-<bookingId>"`. The booking is now `CONFIRMED`. (`UPI` and `WALLET`
behave identically with their own reference prefix.)

### Step 7 — Inspect the resulting booking

**No read endpoint exists** — only `POST /bookings`. Inspect the persisted state in the H2 console
instead:

```sql
SELECT b.id, b.status, b.number_of_rooms, b.check_in_date, b.check_out_date,
       b.total_amount, p.status AS payment_status, p.gateway_reference
FROM bookings b
LEFT JOIN payments p ON p.booking_id = b.id
WHERE b.id = '<booking id>';
```

You should see `CONFIRMED`/`SUCCESS`. Check the affordability side too: re-run Step 5 for the same
dates with `"numberOfRooms": 3` and it fails with **409** `"Only 1 room(s) available but 3
requested"` — two of the three rooms are held by this confirmed booking.

### Step 8 — Cancel the booking and inspect the refund

```bash
curl -s -X POST "http://localhost:8080/bookings/$BOOKING_ID/cancel"
```

Check-in is far more than 24 hours away, so the full amount is refunded — **200 OK**:

```json
{
  "bookingId": "fc9762b6-d421-4baa-b132-dee618ec7ead",
  "status": "CANCELLED",
  "refundAmount": { "amount": 10000.00, "zero": false },
  "refundReference": "REFUND-fc9762b6-d421-4baa-b132-dee618ec7ead"
}
```

Cancelling a second time returns **409** `"Booking cannot be cancelled from status CANCELLED"`, and
the two rooms are available again (Step 5 with `"numberOfRooms": 3` now succeeds).

---

## Testing

```bash
cd hotel-booking
./mvnw clean test
```

**Current status: `BUILD SUCCESS` — 409 tests, 0 failures, 0 errors, 0 skipped** (35 test classes).

Unit tests cover the domain objects, DTO validation, services (with mocked repositories) and
controllers (`MockMvc` standalone setup with the real `ApiExceptionHandler` and validator).
`@DataJpaTest` classes cover the repository queries, and `@SpringBootTest` classes run the real
flows against an in-memory H2.

Two tests specifically target concurrency, and both deliberately run **outside** a test transaction
against a private in-memory database so each attempt is a real, separately committed transaction and
the locks are genuinely exercised:

- **`BookingConcurrencyTest.concurrentBookingsForTheLastRoomMustNotOversell`** — seeds a room type
  with exactly one room and fires four simultaneous bookings for the same dates. Asserts exactly
  **one** success, three rejections and exactly **one** persisted booking. This is what the
  `PESSIMISTIC_WRITE` lock on the room type buys: without it, several threads read "1 available"
  and all save.
- **`PaymentConcurrencyTest.simultaneousPaymentsForTheSameBookingReachTheProcessorOnce`** — fires
  four simultaneous payments for one booking, with the card processor as a Mockito spy. Asserts one
  success, three rejections, **exactly one processor invocation** and exactly one persisted payment.
  The unique constraint would stop duplicate rows, but only the booking row lock stops duplicate
  gateway calls.

Both use a `CountDownLatch` so the threads start together, and a 30-second timeout so a deadlock
fails the build instead of hanging it.

---

## Assumptions and Limitations

### Deliberately mocked or simplified

- **Payment and refund gateways are mocks.** `CardPaymentProcessor`, `UpiPaymentProcessor` and
  `WalletPaymentProcessor` always succeed and return `"CARD-<bookingId>"`, `"UPI-<bookingId>"` or
  `"WALLET-<bookingId>"`. `MockRefundProcessor` always succeeds and returns
  `"REFUND-<bookingId>"`. There is no external integration, no retries, no webhooks and no
  asynchronous processing — so the deterministic failure branches (a `FAILED` payment, a failed
  refund) are reachable only by substituting a failing implementation, which is how the tests
  exercise them.
- **H2 is not a production database.** A file-backed H2 instance with `ddl-auto=update` is used for
  convenience and demo purposes. Schema evolution is implicit and unversioned, and there is no
  Flyway/Liquibase migration, no connection pooling tuning and no production-grade isolation review.
- **No authentication or authorization.** Every endpoint is anonymous. Nothing verifies that the
  caller owns the owner, property, booking or payment they are addressing — `ownerId` and
  `propertyId` are trusted path variables. This is the single biggest gap between this codebase and
  a production service.
- **No distributed locking.** Concurrency is handled with database row locks inside a single JVM
  transaction. That is correct for one application instance against one database; a multi-instance
  deployment would rely on the same database locks holding across nodes (fine for a shared RDBMS)
  and would need real idempotency keys for the payment and refund calls.
- **Some reads are missing.** There is no `GET /properties/{id}` endpoint — discovery is the only
  read path for properties — and no booking retrieval or listing endpoint (bookings can only be
  created, paid for and cancelled), so a booking's state has to be inspected through H2.
- **No payment-expiry or booking-expiry job.** A booking left in `PENDING_PAYMENT` holds its
  inventory indefinitely; there is no timeout that releases it. Only a failed payment or an
  explicit cancellation frees the rooms.
- **`Money` responses carry an extra `zero` flag.** `Money` is a single-component record with an
  `isZero()` accessor, which Jackson serialises as `{"amount": …, "zero": …}`. `amount` is the
  value; hiding `zero` would require touching the value object or adding a Jackson mix-in.

### Discovery scalability trade-off

Date-less discovery keeps its pagination in the database: an `EXISTS` subquery filters to active
properties having at least one active room type, and the amenities and room types for the page are
batch-fetched (`@EntityGraph`, `findByPropertyIdInAndStatus`) so there is no per-property N+1.

The **date-based and guest-count paths fetch every eligible candidate without database pagination**
(the repository is called with `Pageable.unpaged()`), filter in memory for availability and party
capacity, and only then apply `page` and `size` — so the page contents, `totalElements` and
`totalPages` all describe the **filtered** set rather than a raw page. Availability cannot be pushed
into the query this way because peak-per-night occupancy cannot be expressed in a simple SQL
predicate without a night-by-night join, and party capacity is a per-room-type attribute. Correct
and fine at demonstration scale, but the whole candidate set is loaded per request, so it would not
hold up against a very large property catalogue. The production-shaped fix is a denormalised
per-night inventory table with an index, kept in step with bookings, so that both filtering and
paging can happen in the database.

### Possible future improvements

A `GET /properties/{id}` endpoint and a booking read endpoint; expiry of unpaid
bookings; authentication and per-owner authorization; foreign keys with restricted deletes between
`properties.owner_id` and `owners.id`, and between `bookings.room_type_id` and `room_types.id`;
schema migrations; and a real payment gateway behind the existing `PaymentProcessor` abstraction —
which is the seam those abstractions were introduced for.
