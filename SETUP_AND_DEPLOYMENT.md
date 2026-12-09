# THE MOMOS ADDA — Complete Setup, Testing & Deployment Guide (Hindi + English)

## 1. System Architecture
- **Android Cafe Admin & Kiosk App (`app/`)**: Jetpack Compose Material 3 app for the cafe owner with Google Sign-In, Live Orders, Accept/Reject/Status Updates, Menu & Photo Manager (Photo Picker), Daily Sales Analytics, Thermal Bill Printing (`PrintManager`), Delivery Charge Settings, and a built-in Customer Ordering & WhatsApp Bot Simulator.
- **Official WhatsApp + Razorpay Backend (`backend/`)**: Node.js + Express server connecting Meta's official **WhatsApp Business Cloud API**, **Razorpay Payment Links & Webhooks**, and **Firebase Firestore** (Enterprise named database).
- **Database (`firestore.rules` & `firebase-blueprint.json`)**: Zero-trust, user-scoped Firestore collections under `/users/{userId}/...`.

---

## 2. Firebase Database Setup
1. Firebase project (`gen-lang-client-0766704207`) and named Firestore database (`ai-studio-android-themomos-2693cae1-57ce-4b13-829e-06c1fc6cf461`) are configured in `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`.
2. Deploy security rules:
   ```bash
   firebase deploy --only firestore:rules
   ```
3. For the Node.js backend, download a Service Account JSON from **Firebase Console -> Project Settings -> Service Accounts -> Generate New Private Key**, save it as `backend/serviceAccountKey.json` (never commit to Git), and set `CAFE_OWNER_UID` in `backend/.env` to your Google Sign-In UID (visible inside the Android app's **Sales & Settings** tab).

---

## 3. Official WhatsApp Business Cloud API Setup
1. Open [Meta for Developers](https://developers.facebook.com/) -> Create App -> **Business** -> Add **WhatsApp**.
2. Go to **WhatsApp -> API Setup**:
   - Copy your **Phone Number ID** (`WHATSAPP_PHONE_NUMBER_ID`).
   - Generate a **Permanent System User Access Token** (`WHATSAPP_ACCESS_TOKEN`).
   - Copy your **App Secret** (`WHATSAPP_APP_SECRET`).
3. Go to **WhatsApp -> Configuration -> Webhook**:
   - **Callback URL**: `https://your-backend-domain.com/webhook/whatsapp`
   - **Verify Token**: must match `WHATSAPP_VERIFY_TOKEN` in `backend/.env`.
   - Subscribe to the **`messages`** webhook field.
4. Create approved message templates (for notifications sent >24h after customer's last message) in **WhatsApp Manager -> Message Templates** for `order_status_update` and `payment_confirmed`.

---

## 4. Razorpay Payment Gateway & Webhook Setup
1. Log in to [Razorpay Dashboard](https://dashboard.razorpay.com/) -> **Account & Settings -> API Keys** -> Generate Key ID & Key Secret.
2. Go to **Webhooks -> Add New Webhook**:
   - **Webhook URL**: `https://your-backend-domain.com/webhook/razorpay`
   - **Secret**: set a strong secret and paste it into `RAZORPAY_WEBHOOK_SECRET`.
   - **Active Events**: check **`payment_link.paid`** and **`payment.captured`**.
3. **Security Rule**: Orders are NEVER marked paid from customer screenshots. Only verified Razorpay webhook signatures (`x-razorpay-signature`) or manual Cash/COD collection by the cafe owner update payment status to `PAID`.

---

## 5. Backend Deployment (Render / Railway / Google Cloud Run)
```bash
cd backend
cp .env.example .env
# Fill in WhatsApp, Razorpay, and Firebase Admin credentials in .env
npm install
npm start
```
Deploy to **Cloud Run**, **Render**, or **Railway** with `npm start` and paste your live HTTPS URL into the Android app's **Settings -> Backend Webhook URL** so status updates in the Android app automatically dispatch WhatsApp Cloud API messages.

---

## 6. Android APK Build Instructions
1. Open this project in **Android Studio** (or build via CLI).
2. Debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`
3. Release APK / AAB (for Play Store or direct phone install):
   ```bash
   gradle :app:assembleRelease
   ```
4. Install on your cafe tablet/phone and tap **Sign in with Google** using your cafe owner Gmail (`mamtamahek79@gmail.com` or your shop Google account).

---

## 7. Admin Login & Daily Cafe Workflow (आसान गाइड)
1. **Login**: Open **The Momos Adda** app -> tap **Sign in with Google**. First launch automatically loads all **12 menu categories** and default delivery charges.
2. **Incoming Orders**: New WhatsApp or counter orders appear live on the **Orders** tab. Tap **Accept**, **Start Preparing**, **Mark Ready**, **Out for Delivery**, or **Delivered** — each tap logs and dispatches the bilingual WhatsApp reply automatically!
3. **Print Bill**: Tap **Print Bill** on any order card to print a thermal-formatted receipt via Android `PrintManager`.
4. **Menu & Photos**: Open the **Menu** tab to toggle item availability (In Stock / Out of Stock), edit prices in `₹`, add new dishes, or upload real food photos directly from your gallery using Android Photo Picker.
5. **Delivery Charges & Sales**: Open **Sales & Settings** to track today's revenue, paid vs pending totals, and customize delivery fees & free-delivery threshold.

---

## 8. Testing Instructions
- **Backend Unit Tests**:
  ```bash
  node --test backend/test/backend.test.js
  ```
- **Firestore Security Rules Tests** (against local emulator on port 8085):
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android Build & Robolectric Unit Tests**:
  ```bash
  gradle :app:testDebugUnitTest
  ```
