package com.antara.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.antara.app.models.ChatMessage;
import com.antara.app.models.SessionRecord;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AntaraDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "antara_local.db";
    private static final int DATABASE_VERSION = 8;

    // Table: Users
    public static final String TABLE_USERS = "users";
    public static final String COL_USER_ID = "id";
    public static final String COL_USER_NAME = "full_name";
    public static final String COL_USER_EMAIL = "email";
    public static final String COL_USER_PASSWORD = "password_hash";
    public static final String COL_USER_PHONE = "phone";
    public static final String COL_USER_CONTACT_NAME = "trusted_contact_name";
    public static final String COL_USER_CONTACT_PHONE = "trusted_contact_phone";
    public static final String COL_USER_CONTACT_EMAIL = "trusted_contact_email";
    public static final String COL_USER_EMAIL_VERIFIED = "email_verified";
    public static final String COL_USER_PHONE_VERIFIED = "phone_verified";
    public static final String COL_USER_CONTACT_VERIFIED = "trusted_contact_verified";
    public static final String COL_USER_MENSTRUAL_PHASE = "menstrual_phase";
    public static final String COL_USER_CYCLE_TRACKING = "cycle_tracking";
    public static final String COL_USER_LAST_PERIOD_DATE = "last_period_date";
    public static final String COL_USER_PERIOD_DURATION = "period_duration_days";
    public static final String COL_USER_CYCLE_LENGTH = "cycle_length_days";
    public static final String COL_USER_STREAK_COUNT = "streak_count";
    public static final String COL_USER_LAST_STREAK_DATE = "last_streak_date";
    public static final String COL_USER_PERSONA = "companion_persona";
    public static final String COL_USER_SUB_PLAN = "subscription_plan";
    public static final String COL_USER_SUB_EXPIRES_AT = "subscription_expires_at";
    public static final String COL_USER_TRIALS_USED = "free_trials_used";
    public static final String COL_USER_CREATED_AT = "created_at";

    // Table: Sessions
    public static final String TABLE_SESSIONS = "sessions";
    public static final String COL_SESS_ID = "id";
    public static final String COL_SESS_USER_ID = "user_id";
    public static final String COL_SESS_DURATION = "duration_minutes";
    public static final String COL_SESS_CATEGORY = "category";
    public static final String COL_SESS_EMOTION = "dominant_emotion";
    public static final String COL_SESS_EMOTIONS_LOG = "emotions_log";
    public static final String COL_SESS_SUMMARY = "summary";
    public static final String COL_SESS_EXCHANGES = "exchanges_count";
    public static final String COL_SESS_COMPLETED_AT = "completed_at";
    public static final String COL_SESS_SYNCED = "synced";
    public static final String COL_SESS_REMOTE_ID = "remote_id";

    // Table: Session Messages (full chat transcript per completed session)
    public static final String TABLE_SESSION_MESSAGES = "session_messages";
    public static final String COL_MSG_ID = "id";
    public static final String COL_MSG_SESSION_ID = "session_id";
    public static final String COL_MSG_USER_ID = "user_id";
    public static final String COL_MSG_ORDER = "message_order";
    public static final String COL_MSG_SENDER = "sender";
    public static final String COL_MSG_TEXT = "message_text";
    public static final String COL_MSG_EMOTION = "emotion";
    public static final String COL_MSG_IS_CRISIS = "is_crisis";
    public static final String COL_MSG_CREATED_AT = "created_at";

    // Table: Feedback
    public static final String TABLE_FEEDBACK = "feedback";
    public static final String COL_FEEDBACK_ID = "id";
    public static final String COL_FEEDBACK_USER_ID = "user_id";
    public static final String COL_FEEDBACK_CATEGORY = "category";
    public static final String COL_FEEDBACK_RATING = "rating";
    public static final String COL_FEEDBACK_TEXT = "feedback_text";
    public static final String COL_FEEDBACK_SYNCED = "synced";
    public static final String COL_FEEDBACK_CREATED_AT = "created_at";

    public AntaraDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createUsersTable = "CREATE TABLE " + TABLE_USERS + " ("
                + COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_USER_NAME + " TEXT, "
                + COL_USER_EMAIL + " TEXT UNIQUE, "
                + COL_USER_PASSWORD + " TEXT, "
                + COL_USER_PHONE + " TEXT, "
                + COL_USER_CONTACT_NAME + " TEXT, "
                + COL_USER_CONTACT_PHONE + " TEXT, "
                + COL_USER_CONTACT_EMAIL + " TEXT, "
                + COL_USER_EMAIL_VERIFIED + " INTEGER DEFAULT 0, "
                + COL_USER_PHONE_VERIFIED + " INTEGER DEFAULT 0, "
                + COL_USER_CONTACT_VERIFIED + " INTEGER DEFAULT 0, "
                + COL_USER_MENSTRUAL_PHASE + " TEXT DEFAULT 'not_tracking', "
                + COL_USER_CYCLE_TRACKING + " INTEGER DEFAULT 0, "
                + COL_USER_LAST_PERIOD_DATE + " TEXT DEFAULT '', "
                + COL_USER_PERIOD_DURATION + " INTEGER DEFAULT 5, "
                + COL_USER_CYCLE_LENGTH + " INTEGER DEFAULT 28, "
                + COL_USER_STREAK_COUNT + " INTEGER DEFAULT 0, "
                + COL_USER_LAST_STREAK_DATE + " TEXT DEFAULT '', "
                + COL_USER_PERSONA + " TEXT DEFAULT '', "
                + COL_USER_SUB_PLAN + " TEXT DEFAULT 'free_trial', "
                + COL_USER_SUB_EXPIRES_AT + " INTEGER DEFAULT 0, "
                + COL_USER_TRIALS_USED + " INTEGER DEFAULT 0, "
                + COL_USER_CREATED_AT + " TEXT)";

        String createSessionsTable = "CREATE TABLE " + TABLE_SESSIONS + " ("
                + COL_SESS_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SESS_USER_ID + " INTEGER, "
                + COL_SESS_DURATION + " INTEGER, "
                + COL_SESS_CATEGORY + " TEXT, "
                + COL_SESS_EMOTION + " TEXT, "
                + COL_SESS_EMOTIONS_LOG + " TEXT DEFAULT '', "
                + COL_SESS_SUMMARY + " TEXT, "
                + COL_SESS_EXCHANGES + " INTEGER, "
                + COL_SESS_COMPLETED_AT + " TEXT, "
                + COL_SESS_SYNCED + " INTEGER DEFAULT 0, "
                + COL_SESS_REMOTE_ID + " TEXT DEFAULT '')";

        String createSessionMessagesTable = "CREATE TABLE IF NOT EXISTS " + TABLE_SESSION_MESSAGES + " ("
                + COL_MSG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_MSG_SESSION_ID + " INTEGER, "
                + COL_MSG_USER_ID + " INTEGER, "
                + COL_MSG_ORDER + " INTEGER, "
                + COL_MSG_SENDER + " TEXT, "
                + COL_MSG_TEXT + " TEXT, "
                + COL_MSG_EMOTION + " TEXT DEFAULT '', "
                + COL_MSG_IS_CRISIS + " INTEGER DEFAULT 0, "
                + COL_MSG_CREATED_AT + " TEXT)";

        String createFeedbackTable = "CREATE TABLE IF NOT EXISTS " + TABLE_FEEDBACK + " ("
                + COL_FEEDBACK_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_FEEDBACK_USER_ID + " INTEGER, "
                + COL_FEEDBACK_CATEGORY + " TEXT, "
                + COL_FEEDBACK_RATING + " INTEGER, "
                + COL_FEEDBACK_TEXT + " TEXT, "
                + COL_FEEDBACK_SYNCED + " INTEGER DEFAULT 0, "
                + COL_FEEDBACK_CREATED_AT + " TEXT)";

        db.execSQL(createUsersTable);
        db.execSQL(createSessionsTable);
        db.execSQL(createSessionMessagesTable);
        db.execSQL(createFeedbackTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_CONTACT_EMAIL + " TEXT DEFAULT ''");
            } catch (Exception ignored) {}
        }
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COL_SESS_EMOTIONS_LOG + " TEXT DEFAULT ''");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_MENSTRUAL_PHASE + " TEXT DEFAULT 'not_tracking'");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_STREAK_COUNT + " INTEGER DEFAULT 0");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_LAST_STREAK_DATE + " TEXT DEFAULT ''");
            } catch (Exception ignored) {}
        }
        if (oldVersion < 4) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COL_SESS_SYNCED + " INTEGER DEFAULT 0");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COL_SESS_REMOTE_ID + " TEXT DEFAULT ''");
            } catch (Exception ignored) {}
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SESSION_MESSAGES + " ("
                    + COL_MSG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_MSG_SESSION_ID + " INTEGER, "
                    + COL_MSG_USER_ID + " INTEGER, "
                    + COL_MSG_ORDER + " INTEGER, "
                    + COL_MSG_SENDER + " TEXT, "
                    + COL_MSG_TEXT + " TEXT, "
                    + COL_MSG_EMOTION + " TEXT DEFAULT '', "
                    + COL_MSG_IS_CRISIS + " INTEGER DEFAULT 0, "
                    + COL_MSG_CREATED_AT + " TEXT)");
        }
        if (oldVersion < 5) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_CYCLE_TRACKING + " INTEGER DEFAULT 0");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_LAST_PERIOD_DATE + " TEXT DEFAULT ''");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_PERIOD_DURATION + " INTEGER DEFAULT 5");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_CYCLE_LENGTH + " INTEGER DEFAULT 28");
            } catch (Exception ignored) {}
        }
        if (oldVersion < 6) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_PERSONA + " TEXT DEFAULT ''");
            } catch (Exception ignored) {}
        }
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_FEEDBACK + " ("
                + COL_FEEDBACK_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_FEEDBACK_USER_ID + " INTEGER, "
                + COL_FEEDBACK_CATEGORY + " TEXT, "
                + COL_FEEDBACK_RATING + " INTEGER, "
                + COL_FEEDBACK_TEXT + " TEXT, "
                + COL_FEEDBACK_SYNCED + " INTEGER DEFAULT 0, "
                + COL_FEEDBACK_CREATED_AT + " TEXT)");
        if (oldVersion < 7) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_FEEDBACK + " ADD COLUMN " + COL_FEEDBACK_SYNCED + " INTEGER DEFAULT 0");
            } catch (Exception ignored) {}
        }
        if (oldVersion < 8) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_SUB_PLAN + " TEXT DEFAULT 'free_trial'");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_SUB_EXPIRES_AT + " INTEGER DEFAULT 0");
            } catch (Exception ignored) {}
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_USER_TRIALS_USED + " INTEGER DEFAULT 0");
            } catch (Exception ignored) {}
            try {
                db.execSQL("UPDATE " + TABLE_USERS + " SET " + COL_USER_TRIALS_USED + " = MIN(5, (SELECT COUNT(*) FROM "
                        + TABLE_SESSIONS + " WHERE " + TABLE_SESSIONS + "." + COL_SESS_USER_ID + " = "
                        + TABLE_USERS + "." + COL_USER_ID + "))");
            } catch (Exception ignored) {}
        }
    }

    // Password Hashing
    public static String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(password.hashCode());
        }
    }

    // User Registration
    public long registerUser(String name, String email, String password, String phone, 
                             String contactName, String contactPhone) {
        return registerUser(name, email, password, phone, contactName, contactPhone, "");
    }

    public long registerUser(String name, String email, String password, String phone, 
                             String contactName, String contactPhone, String contactEmail) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USER_NAME, name);
        values.put(COL_USER_EMAIL, email.trim().toLowerCase(Locale.ROOT));
        values.put(COL_USER_PASSWORD, hashPassword(password));
        values.put(COL_USER_PHONE, phone != null ? phone.trim() : "");
        values.put(COL_USER_CONTACT_NAME, contactName != null ? contactName.trim() : "");
        values.put(COL_USER_CONTACT_PHONE, contactPhone != null ? contactPhone.trim() : "");
        values.put(COL_USER_CONTACT_EMAIL, contactEmail != null ? contactEmail.trim().toLowerCase(Locale.ROOT) : "");
        values.put(COL_USER_EMAIL_VERIFIED, 0);
        values.put(COL_USER_PHONE_VERIFIED, 0);
        values.put(COL_USER_CONTACT_VERIFIED, 0);
        values.put(COL_USER_MENSTRUAL_PHASE, "not_tracking");
        values.put(COL_USER_CYCLE_TRACKING, 0);
        values.put(COL_USER_LAST_PERIOD_DATE, "");
        values.put(COL_USER_PERIOD_DURATION, 5);
        values.put(COL_USER_CYCLE_LENGTH, 28);
        values.put(COL_USER_STREAK_COUNT, 0);
        values.put(COL_USER_LAST_STREAK_DATE, "");
        values.put(COL_USER_PERSONA, "");
        values.put(COL_USER_SUB_PLAN, "free_trial");
        values.put(COL_USER_SUB_EXPIRES_AT, 0L);
        values.put(COL_USER_TRIALS_USED, 0);
        values.put(COL_USER_CREATED_AT, new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));

        return db.insert(TABLE_USERS, null, values);
    }

    // User Login
    public long authenticateUser(String email, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        String hashedPassword = hashPassword(password);
        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_USER_ID}, 
                COL_USER_EMAIL + "=? AND " + COL_USER_PASSWORD + "=?", 
                new String[]{email.trim().toLowerCase(Locale.ROOT), hashedPassword}, 
                null, null, null);

        long userId = -1;
        if (cursor != null && cursor.moveToFirst()) {
            userId = cursor.getLong(0);
            cursor.close();
        }
        return userId;
    }

    public static class UserProfile {
        public final long id;
        public final String fullName;
        public final String email;
        public final String phone;
        public final String trustedContactName;
        public final String trustedContactPhone;
        public final String trustedContactEmail;
        public final String menstrualPhase;
        public final int streakCount;
        public final boolean cycleTracking;
        public final String lastPeriodDate;
        public final int periodDurationDays;
        public final int cycleLengthDays;
        public final String companionPersona;
        public final String subscriptionPlan;
        public final long subscriptionExpiresAt;
        public final int freeTrialsUsed;

        public UserProfile(long id, String fullName, String email, String phone,
                           String trustedContactName, String trustedContactPhone, String trustedContactEmail,
                           String menstrualPhase, int streakCount) {
            this(id, fullName, email, phone, trustedContactName, trustedContactPhone,
                    trustedContactEmail, menstrualPhase, streakCount, false, "", 5, 28, "", "free_trial", 0L, 0);
        }

        public UserProfile(long id, String fullName, String email, String phone,
                           String trustedContactName, String trustedContactPhone, String trustedContactEmail,
                           String menstrualPhase, int streakCount,
                           boolean cycleTracking, String lastPeriodDate,
                           int periodDurationDays, int cycleLengthDays) {
            this(id, fullName, email, phone, trustedContactName, trustedContactPhone,
                    trustedContactEmail, menstrualPhase, streakCount, cycleTracking,
                    lastPeriodDate, periodDurationDays, cycleLengthDays, "", "free_trial", 0L, 0);
        }

        public UserProfile(long id, String fullName, String email, String phone,
                           String trustedContactName, String trustedContactPhone, String trustedContactEmail,
                           String menstrualPhase, int streakCount,
                           boolean cycleTracking, String lastPeriodDate,
                           int periodDurationDays, int cycleLengthDays, String companionPersona) {
            this(id, fullName, email, phone, trustedContactName, trustedContactPhone,
                    trustedContactEmail, menstrualPhase, streakCount, cycleTracking,
                    lastPeriodDate, periodDurationDays, cycleLengthDays, companionPersona, "free_trial", 0L, 0);
        }

        public UserProfile(long id, String fullName, String email, String phone,
                           String trustedContactName, String trustedContactPhone, String trustedContactEmail,
                           String menstrualPhase, int streakCount,
                           boolean cycleTracking, String lastPeriodDate,
                           int periodDurationDays, int cycleLengthDays, String companionPersona,
                           String subscriptionPlan, long subscriptionExpiresAt, int freeTrialsUsed) {
            this.id = id;
            this.fullName = fullName != null ? fullName : "Antara Friend";
            this.email = email != null ? email : "";
            this.phone = phone != null ? phone : "";
            this.trustedContactName = trustedContactName != null ? trustedContactName : "";
            this.trustedContactPhone = trustedContactPhone != null ? trustedContactPhone : "";
            this.trustedContactEmail = trustedContactEmail != null ? trustedContactEmail : "";
            this.menstrualPhase = menstrualPhase != null ? menstrualPhase : "not_tracking";
            this.streakCount = streakCount;
            this.cycleTracking = cycleTracking;
            this.lastPeriodDate = lastPeriodDate != null ? lastPeriodDate : "";
            this.periodDurationDays = periodDurationDays > 0 ? periodDurationDays : 5;
            this.cycleLengthDays = cycleLengthDays > 0 ? cycleLengthDays : 28;
            this.companionPersona = companionPersona != null ? companionPersona : "";
            this.subscriptionPlan = (subscriptionPlan != null && !subscriptionPlan.isEmpty()) ? subscriptionPlan : "free_trial";
            this.subscriptionExpiresAt = subscriptionExpiresAt;
            this.freeTrialsUsed = Math.max(0, freeTrialsUsed);
        }
    }

    public UserProfile getUserProfile(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, null, COL_USER_ID + "=?", 
                new String[]{String.valueOf(userId)}, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            String name = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME));
            String email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL));
            String phone = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PHONE));
            String contactName = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_CONTACT_NAME));
            String contactPhone = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_CONTACT_PHONE));
            
            String contactEmail = "";
            int emailIdx = cursor.getColumnIndex(COL_USER_CONTACT_EMAIL);
            if (emailIdx != -1) contactEmail = cursor.getString(emailIdx);

            String phase = "not_tracking";
            int phaseIdx = cursor.getColumnIndex(COL_USER_MENSTRUAL_PHASE);
            if (phaseIdx != -1) {
                String p = cursor.getString(phaseIdx);
                if (p != null) phase = p;
            }

            int streak = 0;
            int streakIdx = cursor.getColumnIndex(COL_USER_STREAK_COUNT);
            if (streakIdx != -1) streak = cursor.getInt(streakIdx);

            boolean cycleTracking = false;
            int ctIdx = cursor.getColumnIndex(COL_USER_CYCLE_TRACKING);
            if (ctIdx != -1) cycleTracking = cursor.getInt(ctIdx) == 1;

            String lastPeriodDate = "";
            int lpIdx = cursor.getColumnIndex(COL_USER_LAST_PERIOD_DATE);
            if (lpIdx != -1) {
                String lp = cursor.getString(lpIdx);
                if (lp != null) lastPeriodDate = lp;
            }

            int periodDays = 5;
            int pdIdx = cursor.getColumnIndex(COL_USER_PERIOD_DURATION);
            if (pdIdx != -1 && cursor.getInt(pdIdx) > 0) periodDays = cursor.getInt(pdIdx);

            int cycleDays = 28;
            int clIdx = cursor.getColumnIndex(COL_USER_CYCLE_LENGTH);
            if (clIdx != -1 && cursor.getInt(clIdx) > 0) cycleDays = cursor.getInt(clIdx);

            String persona = "";
            int pIdx = cursor.getColumnIndex(COL_USER_PERSONA);
            if (pIdx != -1) {
                String ps = cursor.getString(pIdx);
                if (ps != null) persona = ps;
            }

            String subPlan = "free_trial";
            int spIdx = cursor.getColumnIndex(COL_USER_SUB_PLAN);
            if (spIdx != -1) {
                String sp = cursor.getString(spIdx);
                if (sp != null && !sp.isEmpty()) subPlan = sp;
            }

            long subExpiresAt = 0L;
            int seIdx = cursor.getColumnIndex(COL_USER_SUB_EXPIRES_AT);
            if (seIdx != -1) subExpiresAt = cursor.getLong(seIdx);

            int trialsUsed = 0;
            int tuIdx = cursor.getColumnIndex(COL_USER_TRIALS_USED);
            if (tuIdx != -1) trialsUsed = cursor.getInt(tuIdx);

            cursor.close();
            return new UserProfile(userId, name, email, phone, contactName, contactPhone, contactEmail,
                    phase, streak, cycleTracking, lastPeriodDate, periodDays, cycleDays, persona,
                    subPlan, subExpiresAt, trialsUsed);
        }
        if (cursor != null) cursor.close();
        return null;
    }

    // Update Emergency Contact
    public boolean updateEmergencyContact(long userId, String contactName, String contactPhone) {
        return updateEmergencyContact(userId, contactName, contactPhone, "");
    }

    public boolean updateEmergencyContact(long userId, String contactName, String contactPhone, String contactEmail) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_CONTACT_NAME, contactName != null ? contactName.trim() : "");
        cv.put(COL_USER_CONTACT_PHONE, contactPhone != null ? contactPhone.trim() : "");
        cv.put(COL_USER_CONTACT_EMAIL, contactEmail != null ? contactEmail.trim().toLowerCase(Locale.ROOT) : "");
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    // Update User Profile Details
    public boolean updateUserProfile(long userId, String fullName, String email, String phone) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_NAME, fullName != null ? fullName.trim() : "");
        cv.put(COL_USER_EMAIL, email != null ? email.trim().toLowerCase(Locale.ROOT) : "");
        cv.put(COL_USER_PHONE, phone != null ? phone.trim() : "");
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    // Update Menstrual Cycle Settings
    public boolean updateMenstrualPhase(long userId, String phase) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_MENSTRUAL_PHASE, phase != null ? phase : "not_tracking");
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    public boolean updateCompanionPersona(long userId, String personaKey) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_PERSONA, personaKey != null ? personaKey.trim() : "");
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    public boolean updateSubscription(long userId, String planKey, long expiresAtMs) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_SUB_PLAN, planKey != null ? planKey.trim() : "free_trial");
        cv.put(COL_USER_SUB_EXPIRES_AT, expiresAtMs);
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    public int incrementFreeTrialsUsed(long userId) {
        if (userId <= 0) return 0;
        SQLiteDatabase db = this.getWritableDatabase();
        int current = 0;
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_TRIALS_USED},
                COL_USER_ID + "=?", new String[]{String.valueOf(userId)}, null, null, null);
        if (c != null && c.moveToFirst()) {
            current = c.getInt(0);
            c.close();
        }
        int next = current + 1;
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_TRIALS_USED, next);
        db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return next;
    }

    public boolean updateCycleSettings(long userId, boolean trackingEnabled, String lastPeriodDate,
                                       int periodDurationDays, int cycleLengthDays, String computedPhase) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_CYCLE_TRACKING, trackingEnabled ? 1 : 0);
        cv.put(COL_USER_LAST_PERIOD_DATE, lastPeriodDate != null ? lastPeriodDate.trim() : "");
        cv.put(COL_USER_PERIOD_DURATION, periodDurationDays);
        cv.put(COL_USER_CYCLE_LENGTH, cycleLengthDays);
        cv.put(COL_USER_MENSTRUAL_PHASE, computedPhase != null ? computedPhase : "not_tracking");
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    // Update Verification Status
    public boolean setVerification(long userId, String field, boolean verified) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(field, verified ? 1 : 0);
        int rows = db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    public boolean isEmailExists(String email) {
        if (email == null || email.trim().isEmpty()) return false;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_ID},
                COL_USER_EMAIL + "=?", new String[]{email.trim().toLowerCase(Locale.ROOT)},
                null, null, null);
        boolean exists = (c != null && c.moveToFirst());
        if (c != null) c.close();
        return exists;
    }

    public String[] getNameAndPhoneByEmail(String email) {
        if (email == null || email.trim().isEmpty()) return null;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_NAME, COL_USER_PHONE},
                COL_USER_EMAIL + "=?", new String[]{email.trim().toLowerCase(Locale.ROOT)},
                null, null, null);
        String[] result = null;
        if (c != null && c.moveToFirst()) {
            String n = c.getString(0);
            String p = c.getString(1);
            result = new String[]{n != null ? n : "", p != null ? p : ""};
            c.close();
        } else if (c != null) {
            c.close();
        }
        return result;
    }

    public boolean updatePasswordByEmail(String email, String newPassword) {
        if (email == null || email.trim().isEmpty() || newPassword == null || newPassword.isEmpty()) {
            return false;
        }
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_USER_PASSWORD, hashPassword(newPassword));
        int rows = db.update(TABLE_USERS, cv, COL_USER_EMAIL + "=?",
                new String[]{email.trim().toLowerCase(Locale.ROOT)});
        return rows > 0;
    }

    public boolean isEmailVerified(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_EMAIL_VERIFIED},
                COL_USER_ID + "=?", new String[]{String.valueOf(userId)},
                null, null, null);
        boolean verified = false;
        if (c != null && c.moveToFirst()) {
            verified = c.getInt(0) == 1;
            c.close();
        }
        return verified;
    }

    // Permanently delete a user and all associated local data
    public boolean deleteUserAccount(long userId) {
        if (userId <= 0) return false;
        SQLiteDatabase db = this.getWritableDatabase();
        String[] args = new String[]{String.valueOf(userId)};
        db.beginTransaction();
        try {
            db.delete(TABLE_SESSION_MESSAGES, COL_MSG_USER_ID + "=?", args);
            db.delete(TABLE_SESSIONS, COL_SESS_USER_ID + "=?", args);
            db.delete(TABLE_FEEDBACK, COL_FEEDBACK_USER_ID + "=?", args);
            int rows = db.delete(TABLE_USERS, COL_USER_ID + "=?", args);
            db.setTransactionSuccessful();
            return rows > 0;
        } finally {
            db.endTransaction();
        }
    }

    // Save Session Record (with optional emotionsLog)
    public long saveSession(long userId, int durationMinutes, String category, 
                            String dominantEmotion, String summary, int exchangesCount) {
        return saveSession(userId, durationMinutes, category, dominantEmotion, summary, exchangesCount, "");
    }

    public long saveSession(long userId, int durationMinutes, String category, 
                            String dominantEmotion, String summary, int exchangesCount, String emotionsLog) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SESS_USER_ID, userId);
        cv.put(COL_SESS_DURATION, durationMinutes);
        cv.put(COL_SESS_CATEGORY, category);
        cv.put(COL_SESS_EMOTION, dominantEmotion);
        cv.put(COL_SESS_EMOTIONS_LOG, emotionsLog != null ? emotionsLog : "");
        cv.put(COL_SESS_SUMMARY, summary);
        cv.put(COL_SESS_EXCHANGES, exchangesCount);
        cv.put(COL_SESS_COMPLETED_AT, new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date()));

        long sessId = db.insert(TABLE_SESSIONS, null, cv);
        updateUserStreak(userId);
        return sessId;
    }

    // Insert or update an ongoing/completed session and replace its transcript messages atomically
    public long saveOrUpdateSession(long existingSessionId, long userId, int durationMinutes, String category,
                                    String dominantEmotion, String summary, int exchangesCount,
                                    String emotionsLog, List<ChatMessage> messages) {
        SQLiteDatabase db = this.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date());
        ContentValues cv = new ContentValues();
        cv.put(COL_SESS_USER_ID, userId);
        cv.put(COL_SESS_DURATION, durationMinutes);
        cv.put(COL_SESS_CATEGORY, category != null ? category : "daily_routine");
        cv.put(COL_SESS_EMOTION, dominantEmotion != null ? dominantEmotion : "calm_grounded");
        cv.put(COL_SESS_EMOTIONS_LOG, emotionsLog != null ? emotionsLog : "");
        cv.put(COL_SESS_SUMMARY, summary != null ? summary : "");
        cv.put(COL_SESS_EXCHANGES, exchangesCount);
        cv.put(COL_SESS_COMPLETED_AT, now);
        cv.put(COL_SESS_SYNCED, 0);

        long sessionId = existingSessionId;
        if (sessionId > 0) {
            int updated = db.update(TABLE_SESSIONS, cv,
                    COL_SESS_ID + "=? AND " + COL_SESS_USER_ID + "=?",
                    new String[]{String.valueOf(sessionId), String.valueOf(userId)});
            if (updated <= 0) {
                sessionId = -1;
            }
        }
        if (sessionId <= 0) {
            sessionId = db.insert(TABLE_SESSIONS, null, cv);
        }

        if (sessionId > 0 && messages != null && !messages.isEmpty()) {
            db.delete(TABLE_SESSION_MESSAGES, COL_MSG_SESSION_ID + "=?", new String[]{String.valueOf(sessionId)});
            saveSessionMessages(sessionId, userId, messages);
            updateUserStreak(userId);
        }
        return sessionId;
    }

    // Streak Calculation
    public void updateUserStreak(long userId) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            Cursor cursor = db.query(TABLE_USERS, new String[]{COL_USER_STREAK_COUNT, COL_USER_LAST_STREAK_DATE}, 
                    COL_USER_ID + "=?", new String[]{String.valueOf(userId)}, null, null, null);
            
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            String today = sdf.format(new Date());

            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, -1);
            String yesterday = sdf.format(cal.getTime());

            int currentStreak = 0;
            String lastDate = "";

            if (cursor != null && cursor.moveToFirst()) {
                currentStreak = cursor.getInt(0);
                lastDate = cursor.getString(1);
                cursor.close();
            }

            int newStreak = currentStreak;
            if (lastDate == null || lastDate.isEmpty()) {
                newStreak = 1;
            } else if (lastDate.equals(today)) {
                // Already reflected today, streak stays intact
                return;
            } else if (lastDate.equals(yesterday)) {
                newStreak = currentStreak + 1;
            } else {
                newStreak = 1;
            }

            ContentValues cv = new ContentValues();
            cv.put(COL_USER_STREAK_COUNT, newStreak);
            cv.put(COL_USER_LAST_STREAK_DATE, today);
            db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(userId)});
        } catch (Exception ignored) {}
    }

    public int getUserStreak(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_USER_STREAK_COUNT, COL_USER_LAST_STREAK_DATE},
                COL_USER_ID + "=?", new String[]{String.valueOf(userId)}, null, null, null);
        int streak = 0;
        String lastDate = "";
        if (cursor != null && cursor.moveToFirst()) {
            streak = cursor.getInt(0);
            lastDate = cursor.getString(1);
            cursor.close();
        }
        if (streak <= 0 || lastDate == null || lastDate.trim().isEmpty()) {
            return 0;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = sdf.format(new Date());
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -1);
        String yesterday = sdf.format(cal.getTime());
        String cleanLast = lastDate.trim();
        if (cleanLast.equals(today) || cleanLast.equals(yesterday)) {
            return streak;
        }
        return 0;
    }

    public static class FeedbackRecord {
        public final long id;
        public final String category;
        public final int rating;
        public final String text;

        public FeedbackRecord(long id, String category, int rating, String text) {
            this.id = id;
            this.category = category;
            this.rating = rating;
            this.text = text;
        }
    }

    // Save Feedback
    public long saveFeedback(long userId, String category, int rating, String text) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_FEEDBACK_USER_ID, userId);
        cv.put(COL_FEEDBACK_CATEGORY, category != null ? category : "General");
        cv.put(COL_FEEDBACK_RATING, rating);
        cv.put(COL_FEEDBACK_TEXT, text != null ? text.trim() : "");
        cv.put(COL_FEEDBACK_SYNCED, 0);
        cv.put(COL_FEEDBACK_CREATED_AT, new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
        return db.insert(TABLE_FEEDBACK, null, cv);
    }

    public List<FeedbackRecord> getUnsyncedFeedback(long userId) {
        List<FeedbackRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.query(TABLE_FEEDBACK,
                new String[]{COL_FEEDBACK_ID, COL_FEEDBACK_CATEGORY, COL_FEEDBACK_RATING, COL_FEEDBACK_TEXT},
                COL_FEEDBACK_USER_ID + "=? AND (" + COL_FEEDBACK_SYNCED + "=0 OR " + COL_FEEDBACK_SYNCED + " IS NULL)",
                new String[]{String.valueOf(userId)}, null, null, COL_FEEDBACK_ID + " ASC");
        if (c != null && c.moveToFirst()) {
            do {
                list.add(new FeedbackRecord(c.getLong(0), c.getString(1), c.getInt(2), c.getString(3)));
            } while (c.moveToNext());
            c.close();
        }
        return list;
    }

    public void markFeedbackSynced(long feedbackId) {
        if (feedbackId <= 0) return;
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_FEEDBACK_SYNCED, 1);
        db.update(TABLE_FEEDBACK, cv, COL_FEEDBACK_ID + "=?", new String[]{String.valueOf(feedbackId)});
    }

    public int getLocalTableCount(String tableName) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + tableName, null);
        int count = 0;
        if (c != null && c.moveToFirst()) {
            count = c.getInt(0);
            c.close();
        }
        return count;
    }

    // Get Sessions for User
    public List<SessionRecord> getUserSessions(long userId) {
        List<SessionRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_SESSIONS, null, COL_SESS_USER_ID + "=?", 
                new String[]{String.valueOf(userId)}, null, null, COL_SESS_ID + " DESC");

        if (cursor != null && cursor.moveToFirst()) {
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SESS_ID));
                int duration = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SESS_DURATION));
                String cat = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_CATEGORY));
                String emotion = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_EMOTION));
                String summary = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_SUMMARY));
                int count = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SESS_EXCHANGES));
                String date = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_COMPLETED_AT));

                String emotionsLog = "";
                int logIdx = cursor.getColumnIndex(COL_SESS_EMOTIONS_LOG);
                if (logIdx != -1) emotionsLog = cursor.getString(logIdx);

                list.add(new SessionRecord(id, userId, duration, cat, emotion, summary, count, date, emotionsLog));
            } while (cursor.moveToNext());
            cursor.close();
        }
        return list;
    }

    // Save full chat transcript for a completed session
    public void saveSessionMessages(long sessionId, long userId, List<ChatMessage> messages) {
        if (sessionId <= 0 || messages == null || messages.isEmpty()) return;
        SQLiteDatabase db = this.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
        db.beginTransaction();
        try {
            for (int i = 0; i < messages.size(); i++) {
                ChatMessage msg = messages.get(i);
                ContentValues cv = new ContentValues();
                cv.put(COL_MSG_SESSION_ID, sessionId);
                cv.put(COL_MSG_USER_ID, userId);
                cv.put(COL_MSG_ORDER, i);
                cv.put(COL_MSG_SENDER, msg.isUser() ? "user" : "bot");
                cv.put(COL_MSG_TEXT, msg.getText() != null ? msg.getText() : "");
                cv.put(COL_MSG_EMOTION, msg.getEmotion() != null ? msg.getEmotion() : "");
                cv.put(COL_MSG_IS_CRISIS, msg.isCrisis() ? 1 : 0);
                cv.put(COL_MSG_CREATED_AT, now);
                db.insert(TABLE_SESSION_MESSAGES, null, cv);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // Retrieve full chat transcript for a completed session
    public List<ChatMessage> getSessionMessages(long sessionId) {
        List<ChatMessage> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_SESSION_MESSAGES, null, COL_MSG_SESSION_ID + "=?",
                new String[]{String.valueOf(sessionId)}, null, null, COL_MSG_ORDER + " ASC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                String sender = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_SENDER));
                String text = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_TEXT));
                String emotion = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_EMOTION));
                boolean isCrisis = cursor.getInt(cursor.getColumnIndexOrThrow(COL_MSG_IS_CRISIS)) == 1;
                boolean isUser = "user".equalsIgnoreCase(sender);
                list.add(new ChatMessage(text, isUser, (emotion != null && !emotion.isEmpty()) ? emotion : null, isCrisis));
            } while (cursor.moveToNext());
            cursor.close();
        }
        return list;
    }

    // Cloud Sync Helpers
    public String getPasswordHashByUserId(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_USER_PASSWORD},
                COL_USER_ID + "=?", new String[]{String.valueOf(userId)}, null, null, null);
        String hash = "";
        if (cursor != null && cursor.moveToFirst()) {
            hash = cursor.getString(0);
            cursor.close();
        }
        return hash != null ? hash : "";
    }

    public String getLastStreakDate(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_USER_LAST_STREAK_DATE},
                COL_USER_ID + "=?", new String[]{String.valueOf(userId)}, null, null, null);
        String date = "";
        if (cursor != null && cursor.moveToFirst()) {
            date = cursor.getString(0);
            cursor.close();
        }
        return date != null ? date : "";
    }

    public List<SessionRecord> getUnsyncedSessions(long userId) {
        List<SessionRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_SESSIONS, null,
                COL_SESS_USER_ID + "=? AND (" + COL_SESS_SYNCED + "=0 OR " + COL_SESS_SYNCED + " IS NULL)",
                new String[]{String.valueOf(userId)}, null, null, COL_SESS_ID + " ASC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SESS_ID));
                int duration = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SESS_DURATION));
                String cat = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_CATEGORY));
                String emotion = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_EMOTION));
                String summary = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_SUMMARY));
                int count = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SESS_EXCHANGES));
                String date = cursor.getString(cursor.getColumnIndexOrThrow(COL_SESS_COMPLETED_AT));
                String emotionsLog = "";
                int logIdx = cursor.getColumnIndex(COL_SESS_EMOTIONS_LOG);
                if (logIdx != -1) emotionsLog = cursor.getString(logIdx);
                list.add(new SessionRecord(id, userId, duration, cat, emotion, summary, count, date, emotionsLog));
            } while (cursor.moveToNext());
            cursor.close();
        }
        return list;
    }

    public void markSessionSynced(long sessionId, String remoteId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SESS_SYNCED, 1);
        if (remoteId != null) cv.put(COL_SESS_REMOTE_ID, remoteId);
        db.update(TABLE_SESSIONS, cv, COL_SESS_ID + "=?", new String[]{String.valueOf(sessionId)});
    }

    public long upsertCloudUser(String name, String email, String passwordHash, String phone,
                                String contactName, String contactPhone, String contactEmail,
                                String menstrualPhase, int streakCount, String lastStreakDate) {
        if (email == null || email.trim().isEmpty()) return -1;
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        SQLiteDatabase db = this.getWritableDatabase();

        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_USER_ID, COL_USER_STREAK_COUNT},
                COL_USER_EMAIL + "=?", new String[]{normEmail}, null, null, null);
        long existingId = -1;
        int existingStreak = 0;
        if (cursor != null && cursor.moveToFirst()) {
            existingId = cursor.getLong(0);
            existingStreak = cursor.getInt(1);
            cursor.close();
        }

        ContentValues cv = new ContentValues();
        cv.put(COL_USER_NAME, name != null ? name : "Friend");
        cv.put(COL_USER_EMAIL, normEmail);
        if (passwordHash != null && !passwordHash.isEmpty()) cv.put(COL_USER_PASSWORD, passwordHash);
        cv.put(COL_USER_PHONE, phone != null ? phone : "");
        cv.put(COL_USER_CONTACT_NAME, contactName != null ? contactName : "");
        cv.put(COL_USER_CONTACT_PHONE, contactPhone != null ? contactPhone : "");
        cv.put(COL_USER_CONTACT_EMAIL, contactEmail != null ? contactEmail : "");
        cv.put(COL_USER_MENSTRUAL_PHASE, (menstrualPhase != null && !menstrualPhase.isEmpty()) ? menstrualPhase : "not_tracking");
        cv.put(COL_USER_STREAK_COUNT, Math.max(existingStreak, streakCount));
        if (lastStreakDate != null && !lastStreakDate.isEmpty()) {
            cv.put(COL_USER_LAST_STREAK_DATE, lastStreakDate);
        }

        if (existingId != -1) {
            db.update(TABLE_USERS, cv, COL_USER_ID + "=?", new String[]{String.valueOf(existingId)});
            return existingId;
        } else {
            cv.put(COL_USER_EMAIL_VERIFIED, 0);
            cv.put(COL_USER_PHONE_VERIFIED, 0);
            cv.put(COL_USER_CONTACT_VERIFIED, 0);
            cv.put(COL_USER_CREATED_AT, new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
            return db.insert(TABLE_USERS, null, cv);
        }
    }

    public boolean hasSessionByRemoteIdOrTimestamp(long userId, String remoteId, String completedAt) {
        SQLiteDatabase db = this.getReadableDatabase();
        if (remoteId != null && !remoteId.isEmpty()) {
            Cursor c = db.query(TABLE_SESSIONS, new String[]{COL_SESS_ID},
                    COL_SESS_USER_ID + "=? AND " + COL_SESS_REMOTE_ID + "=?",
                    new String[]{String.valueOf(userId), remoteId}, null, null, null);
            boolean exists = (c != null && c.moveToFirst());
            if (c != null) c.close();
            if (exists) return true;
        }
        if (completedAt != null && !completedAt.isEmpty()) {
            Cursor c2 = db.query(TABLE_SESSIONS, new String[]{COL_SESS_ID},
                    COL_SESS_USER_ID + "=? AND " + COL_SESS_COMPLETED_AT + "=?",
                    new String[]{String.valueOf(userId), completedAt}, null, null, null);
            boolean exists2 = (c2 != null && c2.moveToFirst());
            if (c2 != null) c2.close();
            return exists2;
        }
        return false;
    }

    public long insertCloudSession(long userId, String remoteId, int durationMinutes, String category,
                                   String dominantEmotion, String summary, int exchangesCount,
                                   String completedAt, String emotionsLog) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SESS_USER_ID, userId);
        cv.put(COL_SESS_REMOTE_ID, remoteId != null ? remoteId : "");
        cv.put(COL_SESS_DURATION, durationMinutes);
        cv.put(COL_SESS_CATEGORY, category != null ? category : "daily_routine");
        cv.put(COL_SESS_EMOTION, dominantEmotion != null ? dominantEmotion : "calm_grounded");
        cv.put(COL_SESS_EMOTIONS_LOG, emotionsLog != null ? emotionsLog : "");
        cv.put(COL_SESS_SUMMARY, summary != null ? summary : "");
        cv.put(COL_SESS_EXCHANGES, exchangesCount);
        cv.put(COL_SESS_COMPLETED_AT, completedAt != null ? completedAt : "");
        cv.put(COL_SESS_SYNCED, 1);
        return db.insert(TABLE_SESSIONS, null, cv);
    }
}
