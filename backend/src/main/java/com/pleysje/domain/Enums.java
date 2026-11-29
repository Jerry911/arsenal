package com.pleysje.domain;

/** Small value types used by the domain model. */
public final class Enums {

    private Enums() {
    }

    public enum Role { USER, STAFF, ADMIN }

    public enum WeaponCategory { PISTOL, REVOLVER, RIFLE, CARBINE, SHOTGUN, BLACK_POWDER, AIR_WEAPON, OTHER }

    public enum ActionType { SEMI_AUTOMATIC, BOLT_ACTION, LEVER_ACTION, PUMP_ACTION, BREAK_ACTION, SINGLE_SHOT, REVOLVER, OTHER }

    /** Lifecycle of a weapon in the user's inventory. */
    public enum WeaponStatus { PLANNED, APPLIED, OWNED, DISPOSED }

    /** On which legal basis the weapon is held (Wapenwet 8 juni 2006). */
    public enum LegalBasis { MODEL4, SPORT_SHOOTER_LICENCE, HUNTING_PERMIT, FREELY_AVAILABLE, OTHER }

    public enum LicenceType {
        MODEL4,
        SPORT_SHOOTER_LICENCE,
        PROVISIONAL_SPORT_SHOOTER_LICENCE,
        HUNTING_PERMIT,
        EUROPEAN_FIREARMS_PASS,
        MODEL9,
        CLUB_MEMBERSHIP,
        MEDICAL_CERTIFICATE,
        OTHER;

        /** Documents a range is expected to verify before letting someone shoot. */
        public boolean allowsShooting() {
            return this == MODEL4 || this == SPORT_SHOOTER_LICENCE || this == PROVISIONAL_SPORT_SHOOTER_LICENCE
                    || this == HUNTING_PERMIT;
        }
    }

    /** Legitimate reasons (wettige redenen) of art. 11 §3 9° Wapenwet. */
    public enum Model4Reason {
        SPORT_SHOOTING,
        RECREATIONAL_SHOOTING,
        HUNTING,
        COLLECTOR,
        RISK_ACTIVITY,
        SELF_DEFENCE,
        HISTORICAL_FOLKLORE_SCIENTIFIC,
        PASSIVE_POSSESSION
    }

    public enum Model4Status { DRAFT, GENERATED, SUBMITTED, APPROVED, REFUSED }

    /** Forms Arsenal can prepare. */
    public enum FormType { MODEL4, MODEL9, EFP, COHABITANT }

    /** EU firearms directive categories plus Belgian specifics. */
    public enum Classification { EU_A, EU_B, EU_C, FREELY_AVAILABLE, DEACTIVATED, HISTORICAL }

    public enum AttachmentKind { PHOTO, DOCUMENT, LINK }

    public enum AmmoKind { FACTORY, RELOAD }

    public enum ComponentType { POWDER, PRIMER, BULLET, CASE }

    public enum ListingCategory { WEAPON, PART_PERMIT, PART_FREE, AMMO_RELOADING, OPTICS, ACCESSORY, OTHER }

    public enum ListingStatus { ACTIVE, RESERVED, SOLD, CLOSED }
}
