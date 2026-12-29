package com.edjorge.volunteeringapp.repository.firebase;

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

    public static final class Testers {
        public static final String COLLECTION = "testers";
        public static final String FIELD_ACTIVE = "ativo";
        public static final String FIELD_EMAIL = "email";

        private Testers() {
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
        public static final String FIELD_TESTER = "tester";
        public static final String FIELD_IS_TESTER = "isTester";
        public static final String ROLE_TESTER_VALUE = "tester";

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
        public static final String FIELD_DISPLAY_NAME = "displayName";
        public static final String FIELD_CREATED_AT = "createdAt";

        private Signups() {
        }
    }

    public static final class Absences {
        public static final String SUBCOLLECTION = "absences";
        public static final String FIELD_USER_ID = "userId";
        public static final String FIELD_SHIFT_ID = "shiftId";
        public static final String FIELD_DATE = "date";
        public static final String FIELD_CREATED_AT = "createdAt";

        private Absences() {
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

    public static final class WhatsAppConfig {
        public static final String COLLECTION = "whatsapp_config";
        public static final String DOC_STATUS = "status";
        public static final String DOC_SETTINGS = "settings";
        public static final String DOC_COMMAND = "command";

        public static final String FIELD_BOT_ONLINE = "botOnline";
        public static final String FIELD_SESSION_STATE = "sessionState";
        public static final String FIELD_CONNECTED_PHONE = "connectedPhone";
        public static final String FIELD_QR_BASE64 = "qrBase64";
        public static final String FIELD_PAIRING_CODE = "pairingCode";
        public static final String FIELD_PAIRING_PHONE = "pairingPhone";
        public static final String FIELD_PAIRING_ERROR = "pairingError";
        public static final String FIELD_SELECTED_GROUP_ID = "selectedGroupId";
        public static final String FIELD_SELECTED_GROUP_NAME = "selectedGroupName";
        public static final String FIELD_GROUPS = "groups";
        public static final String FIELD_GROUP_MEMBERS = "groupMembers";
        public static final String FIELD_LAST_COMMAND_ID = "lastCommandId";
        public static final String FIELD_LAST_COMMAND_STATUS = "lastCommandStatus";
        public static final String FIELD_LAST_COMMAND_MESSAGE = "lastCommandMessage";
        public static final String FIELD_LAST_HEARTBEAT = "lastHeartbeat";

        public static final String FIELD_GROUP_ID = "groupId";
        public static final String FIELD_GROUP_NAME = "groupName";
        public static final String FIELD_UPDATED_BY = "updatedBy";
        public static final String FIELD_UPDATED_AT = "updatedAt";

        public static final String FIELD_REQUEST_ID = "requestId";
        public static final String FIELD_ACTION = "action";
        public static final String FIELD_PHONE_NUMBER = "phoneNumber";
        public static final String FIELD_MESSAGE = "message";
        public static final String FIELD_REQUESTED_BY = "requestedBy";
        public static final String FIELD_REQUESTED_AT = "requestedAt";

        private WhatsAppConfig() {
        }
    }

    public static final class WhatsAppLogs {
        public static final String COLLECTION = "whatsapp_logs";
        public static final String FIELD_DATE = "data";
        public static final String FIELD_STATUS = "estado";
        public static final String FIELD_TOTAL_MENTIONS = "totalMencoes";
        public static final String FIELD_DETAIL = "detalhe";

        private WhatsAppLogs() {
        }
    }
}
