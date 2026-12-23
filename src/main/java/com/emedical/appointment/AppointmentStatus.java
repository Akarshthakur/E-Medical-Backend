package com.emedical.appointment;

public enum AppointmentStatus {
    BOOKED,
    IN_CONSULTATION,
    CANCELLED,
    NO_SHOW,
    COMPLETED;

    public boolean canMoveTo(AppointmentStatus next) {
        return switch (this) {
            case BOOKED -> next == IN_CONSULTATION || next == CANCELLED || next == NO_SHOW;
            case IN_CONSULTATION -> next == COMPLETED;
            case CANCELLED, NO_SHOW, COMPLETED -> false;
        };
    }
}
