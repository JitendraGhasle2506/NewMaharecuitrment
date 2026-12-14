package com.maharecruitment.gov.in.workorder.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.workorder.entity.WorkOrderType;
import com.maharecruitment.gov.in.workorder.repository.WorkOrderSequenceRepository;

@Service
public class WorkOrderNumberGenerator {

    private final WorkOrderSequenceRepository workOrderSequenceRepository;

    public WorkOrderNumberGenerator(WorkOrderSequenceRepository workOrderSequenceRepository) {
        this.workOrderSequenceRepository = workOrderSequenceRepository;
    }

    @Transactional
    public String generate(WorkOrderType workOrderType, LocalDate workOrderDate) {
        LocalDate date = workOrderDate == null ? LocalDate.now() : workOrderDate;
        String sequenceKey = "WO-" + date.format(DateTimeFormatter.ofPattern("MMyy", Locale.ROOT));

        workOrderSequenceRepository.initializeSequence(sequenceKey);
        var sequence = workOrderSequenceRepository.findBySequenceKeyForUpdate(sequenceKey).orElseThrow();
        long nextSequence = sequence.getLastSequence() + 1L;
        sequence.setLastSequence(nextSequence);

        return sequenceKey + "-" + String.format(Locale.ROOT, "%05d", nextSequence);
    }
}
