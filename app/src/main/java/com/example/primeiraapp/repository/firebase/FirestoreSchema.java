package com.example.primeiraapp.repository.firebase;

/**
 * Constantes centralizadas do esquema de coleções e campos no Cloud Firestore,
 * alinhadas com {@code firestore.rules}.
 */
public final class FirestoreSchema {

    private FirestoreSchema() {
    }

    public static final class Admins {
        public static final String COLLECTION = "admins";
        public static final String FIELD_ACTIVE = "ativo";
        public static final String FIELD_EMAIL = "email";

        private Admins() {
        }
    }

    public static final class Users {
        public static final String COLLECTION = "Users";
        public static final String FIELD_DISPLAY_NAME = "displayName";
        public static final String FIELD_EMAIL = "email";
        public static final String FIELD_PHONE_NUMBER = "phoneNumber";
        public static final String FIELD_AVAILABILITY = "availability";
        public static final String FIELD_ROLE = "role";
        public static final String FIELD_ADMIN = "admin";
        public static final String FIELD_IS_ADMIN = "isAdmin";
        public static final String ROLE_ADMIN_VALUE = "admin";

        private Users() {
        }
    }

    public static final class Shifts {
        public static final String COLLECTION = "turnos";
        public static final String FIELD_WEEKDAY = "DiaDaSemana";
        public static final String FIELD_START_TIME = "Inicio";
        public static final String FIELD_STATUS = "Status";

        private Shifts() {
        }
    }

    public static final class Signups {
        public static final String SUBCOLLECTION = "signups";
        public static final String FIELD_USER_ID = "userId";
        public static final String FIELD_SHIFT_ID = "shiftId";
        public static final String FIELD_CREATED_AT = "createdAt";

        private Signups() {
        }
    }

    public static final class Birthdays {
        public static final String COLLECTION = "aniversarios";
        public static final String FIELD_NAME = "nome";
        public static final String FIELD_PHONE = "telefone";
        public static final String FIELD_WHATSAPP_ID = "whatsappId";
        public static final String FIELD_DAY = "dia";
        public static final String FIELD_MONTH = "mes";
        public static final String FIELD_ACTIVE = "ativo";
        public static final String FIELD_CREATED_BY = "createdBy";
        public static final String FIELD_UPDATED_AT = "updatedAt";

        private Birthdays() {
        }
    }
}
