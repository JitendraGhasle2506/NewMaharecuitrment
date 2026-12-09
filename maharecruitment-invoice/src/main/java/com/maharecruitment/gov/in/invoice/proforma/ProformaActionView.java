package com.maharecruitment.gov.in.invoice.proforma;

import java.time.LocalDateTime;

public record ProformaActionView(String action, String actor, Integer actorLevel, String remark,
        LocalDateTime actedOn, ProformaStatus toStatus) {
}
