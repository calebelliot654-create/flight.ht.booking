# Flight.ht Bookings — updated source

This ZIP contains the supplied Flight.ht project with the following source changes:

## Implemented in this update

- Kept the existing React/Vite interface and visual styling.
- Fixed the hotel search form's missing latitude/longitude React state (the original page referenced variables that were never declared).
- Added Duffel flight-offer revalidation through `POST /api/flights/offers/{offerId}/revalidate`.
- Added Duffel Stays room-rate retrieval through `POST /api/hotels/search-results/{searchResultId}/rates`.
- Added final hotel quote creation through `POST /api/hotels/rates/{rateId}/quote`.
- Added UI controls to inspect room rates, request final quotes and recheck flight prices.
- Added basic SEO/social metadata, `robots.txt` and a sitemap template. Replace `YOUR-DOMAIN` in the sitemap and robots file after selecting the real domain.
- Kept API credentials server-side and Expedia removed from the environment template.

## Environment variables

Backend hosting environment:

- `DUFFEL_ACCESS_TOKEN`
- `PAYSTACK_SECRET_KEY`
- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `APP_CORS_ORIGIN`

GitHub Actions repository variable:

- `VITE_API_URL` — public HTTPS URL of the deployed backend, without a trailing slash.

Duffel Stays access must be enabled separately on the Duffel account. See https://duffel.com/docs/guides/getting-started-with-stays.

## Important: this is not a production booking release

The supplied project did not contain complete customer authentication, protected customer booking management, a full payment-to-supplier booking workflow, or end-to-end transaction tests. Those features have **not** been represented as completed in this ZIP.

The current booking-request endpoint still saves a request, not a confirmed flight or hotel reservation. The Paystack service still rejects payment when there is no trusted server-side price. The supplier order/booking actions are deliberately not exposed as public endpoints: exposing them without customer payment verification and ownership controls could create supplier charges against the Duffel account.

Before accepting customer money or advertising confirmed reservations, implement and test:

1. Secure registration/login, session expiry and account-owned booking access.
2. Server-side offer/rate revalidation and immutable price/currency persistence.
3. Paystack initialization using the server-stored amount, webhook signature verification, payment reconciliation and refund handling.
4. Duffel flight order creation only after verified payment, with passenger validation and supplier failure handling.
5. Duffel Stays booking creation only after a verified quote/payment path, with guest details and supplier confirmation handling.
6. End-to-end tests against Duffel and Paystack test credentials, then live-mode acceptance tests.
7. Production database migrations/backups, monitoring, privacy/terms/cancellation policies and support operations.

## Build verification status

The ZIP archive was checked and the source files were inspected. A full frontend dependency install/build could not be completed in this environment because package installation timed out. Maven is not installed in this environment, so Java compilation and automated backend tests could not be run here. Do not treat this source as build-verified or production-ready until GitHub Actions builds pass and provider sandbox flows are tested.

## Hosting note

GitHub Pages hosts only the frontend. The Java/Spring backend and PostgreSQL database must run on a backend host and managed database. The existing Docker and GitHub Actions configuration is retained.
