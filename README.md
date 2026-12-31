# VidyaSetu — Indian School Management Android App (Hindi + English)

A mobile-friendly, bilingual (**हिन्दी + English**) Android school management application built with **Kotlin, Jetpack Compose, Material 3, Room SQLite, WorkManager, and Retrofit**.

---

## Core Features

1. **Online Admission & Confirmation SMS**
   - Admission form: Student Name, DOB (`YYYY-MM-DD`), Class, Parent Name, 10-digit Mobile, Address.
   - Persists to `parents` and `students` tables in Room (`SchoolDatabase`) and dispatches an immediate confirmation SMS via **MSG91** or **Fast2SMS** using configurable templates.

2. **Fee Reminders with UPI Payment Links & Webhook Receipt**
   - Admin assigns fee amount and due date per Class or per Student (`fees` table).
   - Generates a **Razorpay / Paytm UPI Payment Link** (`upi_link = true` or standard `upi://pay` deep link).
   - Daily **WorkManager** job (`FeeReminderWorker`) checks unpaid fees and sends SMS reminders **3 days before the due date** and **on the due date**.
   - Webhook processor verifies HMAC-SHA256 (`PAYMENT_WEBHOOK_SECRET`), marks fee as `PAID`, inserts a `payments` record, and auto-sends a receipt SMS to the parent.

3. **Attendance Alerts (10:00 AM Daily Job + Admin Summary)**
   - **Teacher Login** (`PIN: 1234`) displays the class roster with large **Present / Absent** buttons (`attendance` table).
   - Daily **WorkManager** job (`AttendanceAlertWorker`, scheduled for **10:00 AM**) sends `[Student] is Present/Absent today.` to parents.
   - **Admin Dashboard** (`PIN: 9999`) shows live daily attendance totals across all students.

4. **Online Report Card & PDF Download (No Parent Login Required)**
   - Teachers/Admins upload marks via **Manual Entry** or **CSV Upload** (`results` table).
   - Public **Check Result** screen requires **Roll Number + Date of Birth** for privacy and renders the full report card with a **Download PDF** button (`android.graphics.pdf.PdfDocument` + `FileProvider`).

---

## Database Schema (Room SQLite)
- `parents`
- `students`
- `fees`
- `payments`
- `attendance`
- `results`
- `sms_logs` (audit trail of dispatched SMS messages)

---

## Setup Guide: Secrets & Environment Variables

Do **not** commit real keys to `.env.example` or source code. Configure these keys in the **AI Studio Secrets panel** (or your local `.env` file, which is gitignored and read by the Secrets Gradle Plugin into `BuildConfig`):

```properties
SMS_PROVIDER=MSG91            # MSG91 or FAST2SMS
MSG91_AUTH_KEY=...
MSG91_TEMPLATE_ID=...
MSG91_SENDER_ID=SCHLMT
FAST2SMS_API_KEY=...
FAST2SMS_DLT_TEMPLATE_ID=...

PAYMENT_PROVIDER=RAZORPAY     # RAZORPAY or PAYTM
RAZORPAY_KEY_ID=...
RAZORPAY_KEY_SECRET=...
PAYTM_MID=...
PAYTM_MERCHANT_KEY=...
PAYMENT_WEBHOOK_SECRET=...
```

---

## India DLT Registration Steps (Required for MSG91 / Fast2SMS)

Under TRAI regulations in India, transactional school SMS messages require **DLT (Distributed Ledger Technology)** registration before carriers deliver them:

1. **Principal Entity Registration**: Register your school on a telecom DLT portal (e.g., Airtel DLT, Jio TrueConnect, Vodafone Idea DLT, or BSNL DLT) using the school's PAN, GST/Trust certificate, and letterhead. Note your **Entity ID (PE ID)**.
2. **Header / Sender ID Approval**: Apply for a 6-character alphabetic Header (e.g., `SCHLMT`) under the *Service Implicit / Transactional* category.
3. **Register DLT Content Templates**: Register and get approval for these 4 templates (matching your app's configurable templates):
   - **Admission**: `Your admission application for {#var#} has been received.`
   - **Fee Reminder**: `Fee reminder: Rs.{#var#} for {#var#} is due on {#var#}. Pay via UPI: {#var#}`
   - **Fee Receipt**: `Payment of Rs.{#var#} received for {#var#}. Receipt: {#var#}. Thank you!`
   - **Attendance**: `{#var#} is {#var#} today.`
4. **Link with MSG91 or Fast2SMS**:
   - In **MSG91**: Create Flows matching the approved DLT Template IDs, copy your `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, and `MSG91_SENDER_ID` into AI Studio Secrets.
   - In **Fast2SMS**: Sync your Entity ID and DLT templates, then copy `FAST2SMS_API_KEY` and `FAST2SMS_DLT_TEMPLATE_ID` into AI Studio Secrets (and set `SMS_PROVIDER=FAST2SMS`).

---

## Payment Gateway Setup (Razorpay / Paytm Payment Links)

1. **Razorpay**:
   - Create a Razorpay Merchant Account and complete KYC.
   - Generate **Key ID** and **Key Secret** under *Account & Settings -> API Keys*.
   - Enable **Payment Links / UPI** and configure a webhook endpoint pointing to your backend listener for the `payment_link.paid` event; copy the Webhook Secret into `PAYMENT_WEBHOOK_SECRET`.
   - Set `PAYMENT_PROVIDER=RAZORPAY`, `RAZORPAY_KEY_ID`, and `RAZORPAY_KEY_SECRET` in AI Studio Secrets.
2. **Paytm**:
   - Register on Paytm for Business, retrieve your **Merchant ID (`PAYTM_MID`)** and **Merchant Key (`PAYTM_MERCHANT_KEY`)** under *Developer Settings -> API Keys*.
   - Set `PAYMENT_PROVIDER=PAYTM` in AI Studio Secrets.

---

## Staff Demo Access (PINs)
- **Teacher Login**: PIN `1234`
- **Admin Login**: PIN `9999`
- **Parent Result & Admission Portal**: Open immediately with no login required.
