package com.maharecruitment.gov.in.asset.service.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import com.maharecruitment.gov.in.asset.entity.AssetOwnershipType;

/**
 * An asset issued to an employee by the infra team, as shown on the employee's own dashboard.
 * Presentation hints (icon, warranty state) are derived here so pages stay free of business rules and a new
 * asset category needs no template change.
 */
public record EmployeeAssetView(
        Long allocationId,
        String assetName,
        String assetCode,
        String categoryName,
        String makeModel,
        AssetOwnershipType ownershipType,
        LocalDate allocatedDate,
        LocalDate returnedDate,
        LocalDate warrantyExpiryDate,
        LocalDate rentEndDate,
        String allocationStatus,
        String remarks,
        String icon,
        String warrantyState,
        Long warrantyDaysLeft) {

    public static final String WARRANTY_NONE = "NONE";
    public static final String WARRANTY_ACTIVE = "ACTIVE";
    public static final String WARRANTY_EXPIRING = "EXPIRING";
    public static final String WARRANTY_EXPIRED = "EXPIRED";
    private static final long EXPIRING_WITHIN_DAYS = 60;

    /** Builds the view and derives the icon and warranty state as of {@code today}. */
    public static EmployeeAssetView of(Long allocationId, String assetName, String assetCode, String categoryName,
            String makeModel, AssetOwnershipType ownershipType, LocalDate allocatedDate, LocalDate returnedDate,
            LocalDate warrantyExpiryDate, LocalDate rentEndDate, String allocationStatus, String remarks,
            LocalDate today) {
        String state = WARRANTY_NONE;
        Long daysLeft = null;
        if (warrantyExpiryDate != null) {
            daysLeft = ChronoUnit.DAYS.between(today, warrantyExpiryDate);
            state = daysLeft < 0 ? WARRANTY_EXPIRED : daysLeft <= EXPIRING_WITHIN_DAYS ? WARRANTY_EXPIRING : WARRANTY_ACTIVE;
        }
        return new EmployeeAssetView(allocationId, assetName, assetCode, categoryName, makeModel, ownershipType,
                allocatedDate, returnedDate, warrantyExpiryDate, rentEndDate, allocationStatus, remarks,
                iconFor(categoryName, assetName), state, daysLeft);
    }

    /** Still with the employee: issued, or return requested but not yet received. */
    public boolean current() {
        return "ASSIGNED".equals(allocationStatus) || "PENDING_RETURN".equals(allocationStatus);
    }

    /** True when the warranty has ended or ends soon, i.e. worth a visible warning. */
    public boolean warrantyNeedsAttention() {
        return WARRANTY_EXPIRED.equals(warrantyState) || WARRANTY_EXPIRING.equals(warrantyState);
    }

    private static String iconFor(String categoryName, String assetName) {
        String text = ((categoryName == null ? "" : categoryName) + " " + (assetName == null ? "" : assetName))
                .toLowerCase(Locale.ROOT);
        if (text.contains("laptop") || text.contains("notebook")) {
            return "fa-solid fa-laptop";
        }
        if (text.contains("desktop") || text.contains("computer") || text.contains("cpu") || text.contains("workstation")) {
            return "fa-solid fa-desktop";
        }
        if (text.contains("monitor") || text.contains("display") || text.contains("screen")) {
            return "fa-solid fa-display";
        }
        if (text.contains("mobile") || text.contains("phone") || text.contains("tablet")) {
            return "fa-solid fa-mobile-screen-button";
        }
        if (text.contains("printer") || text.contains("scanner")) {
            return "fa-solid fa-print";
        }
        if (text.contains("keyboard") || text.contains("mouse")) {
            return "fa-solid fa-keyboard";
        }
        if (text.contains("headset") || text.contains("headphone")) {
            return "fa-solid fa-headset";
        }
        if (text.contains("router") || text.contains("network") || text.contains("wifi") || text.contains("dongle")) {
            return "fa-solid fa-wifi";
        }
        if (text.contains("camera") || text.contains("webcam")) {
            return "fa-solid fa-video";
        }
        if (text.contains("access") || text.contains("card") || text.contains("token")) {
            return "fa-solid fa-id-card";
        }
        return "fa-solid fa-box-open";
    }
}
