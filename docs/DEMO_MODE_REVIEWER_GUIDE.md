# Demo Mode Reviewer Guide — School Parent App

> No real account, phone number, email, or school credentials are required.

1. Launch **School Parent App** (`com.vivek.schoolparent`).
2. On the Sign-In screen (debug build with internet enabled for initial launch checks), tap **Enter Demo Mode** (`enter_demo_button`).
   - Optional school/child demo lookup code if testing join flow: `DEMO01` (child demo code `DEMOCHILD1`).
3. Verify the **DEMO** badge (`demo_data_badge`) appears across Home, Attendance, Fees, Results, Notices/Diary, Homework, Timetable, Calendar, Curriculum, Library, Digital ID, and Profile.
4. Explore all tabs:
   - **Home:** Child selector, attendance/fees/homework/results summary tiles, bus row.
   - **Fees:** Pending dues banner, installment timeline, multi-template card preview, receipt detail & PDF share.
   - **Learning & Results:** Homework checklist, syllabus, timetable PDF, calendar countdowns, bilingual PDF report card.
   - **Bus Tracking:** Simulated route canvas, stop progress bar, privacy-safe **Contact Transport Desk** button (zero driver phone/call UI).
   - **Profile:** UI Pattern selector (`Aurora Glass`, `Clean Paper`, `Royal Campus`), Language toggle (EN/HI), Feedback Desk, and Sign Out.
5. Exit Demo Mode via **Profile → Sign Out**: `LocalStateWiper.clearAllSessionStores(context)` wipes local session caches, unread stores, demo children, and suite preferences.
6. Confirm permissions in Android App Info: strictly **3** permissions (`INTERNET`, `ACCESS_NETWORK_STATE`, `AD_ID`) — zero location, camera, mic, or notification permissions.
