package com.mecapro.mes.planning.application;

import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.exception.InvalidQueueOrderException;
import com.mecapro.mes.planning.domain.exception.InvalidQueuePositionException;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class QueueService {

    private final OperationScheduleRepository operationScheduleRepository;

    public QueueService(OperationScheduleRepository operationScheduleRepository) {
        this.operationScheduleRepository = operationScheduleRepository;
    }

    public void validateRequestedPosition(int requestedPosition, int currentQueueSize) {
        if (requestedPosition < 1 || requestedPosition > currentQueueSize + 1) {
            throw new InvalidQueuePositionException(
                    "Requested queue position " + requestedPosition + " is invalid for current queue size " + currentQueueSize + ". Allowed: 1.." + (currentQueueSize + 1)
            );
        }
    }

    public void openQueueSlot(UUID workstationId, LocalDate date, UUID shiftId, int targetPosition, Instant now) {
        List<OperationSchedule> activeQueue = operationScheduleRepository.findActiveQueue(workstationId, date, shiftId);
        List<OperationSchedule> affected = activeQueue.stream()
                .filter(s -> s.getQueuePosition() >= targetPosition)
                .toList();

        if (affected.isEmpty()) {
            return;
        }

        int currentMax = operationScheduleRepository.findMaxQueuePosition(workstationId, date, shiftId);
        int offset = currentMax + affected.size() + 1;

        // FASE A: desplazar filas afectadas a rango positivo seguro
        List<Integer> originalPositions = new ArrayList<>();
        for (OperationSchedule s : affected) {
            originalPositions.add(s.getQueuePosition());
            s.setQueuePosition(s.getQueuePosition() + offset);
            s.setUpdatedAt(now);
            operationScheduleRepository.save(s);
        }
        operationScheduleRepository.flush();

        // FASE B: asignar posiciones definitivas contiguas (posicion original + 1)
        for (int i = 0; i < affected.size(); i++) {
            OperationSchedule s = affected.get(i);
            s.setQueuePosition(originalPositions.get(i) + 1);
            s.setUpdatedAt(now);
            operationScheduleRepository.save(s);
        }
        operationScheduleRepository.flush();
    }

    public void compactQueue(UUID workstationId, LocalDate date, UUID shiftId, int vacatedPosition, Instant now) {
        List<OperationSchedule> activeQueue = operationScheduleRepository.findActiveQueue(workstationId, date, shiftId);
        List<OperationSchedule> affected = activeQueue.stream()
                .filter(s -> s.getQueuePosition() > vacatedPosition)
                .toList();

        if (affected.isEmpty()) {
            return;
        }

        int currentMax = operationScheduleRepository.findMaxQueuePosition(workstationId, date, shiftId);
        int offset = currentMax + affected.size() + 1;

        // FASE A: desplazar filas afectadas a rango positivo seguro
        List<Integer> originalPositions = new ArrayList<>();
        for (OperationSchedule s : affected) {
            originalPositions.add(s.getQueuePosition());
            s.setQueuePosition(s.getQueuePosition() + offset);
            s.setUpdatedAt(now);
            operationScheduleRepository.save(s);
        }
        operationScheduleRepository.flush();

        // FASE B: asignar posiciones definitivas contiguas (posicion original - 1)
        for (int i = 0; i < affected.size(); i++) {
            OperationSchedule s = affected.get(i);
            s.setQueuePosition(originalPositions.get(i) - 1);
            s.setUpdatedAt(now);
            operationScheduleRepository.save(s);
        }
        operationScheduleRepository.flush();
    }

    public void reorderQueue(UUID workstationId, LocalDate date, UUID shiftId, List<UUID> orderedScheduleIds, Instant now) {
        List<OperationSchedule> activeQueue = operationScheduleRepository.findActiveQueue(workstationId, date, shiftId);

        if (activeQueue.isEmpty()) {
            if (orderedScheduleIds != null && !orderedScheduleIds.isEmpty()) {
                throw new InvalidQueueOrderException("Queue is empty but ordered schedule IDs were provided");
            }
            return;
        }

        if (orderedScheduleIds == null || orderedScheduleIds.size() != activeQueue.size()) {
            throw new InvalidQueueOrderException(
                    "Ordered schedule IDs size (" + (orderedScheduleIds == null ? 0 : orderedScheduleIds.size()) + ") does not match active queue size (" + activeQueue.size() + ")"
            );
        }

        Set<UUID> set = new HashSet<>(orderedScheduleIds);
        if (set.size() != orderedScheduleIds.size()) {
            throw new InvalidQueueOrderException("Duplicate schedule IDs found in ordered list");
        }

        Map<UUID, OperationSchedule> scheduleMap = activeQueue.stream()
                .collect(Collectors.toMap(OperationSchedule::getId, s -> s));

        if (!scheduleMap.keySet().equals(set)) {
            throw new InvalidQueueOrderException("Ordered schedule IDs must match active queue IDs exactly");
        }

        int currentMax = operationScheduleRepository.findMaxQueuePosition(workstationId, date, shiftId);
        int offset = currentMax + activeQueue.size() + 1;

        // FASE A: desplazar toda la cola a rango temporal positivo
        for (OperationSchedule s : activeQueue) {
            s.setQueuePosition(s.getQueuePosition() + offset);
            s.setUpdatedAt(now);
            operationScheduleRepository.save(s);
        }
        operationScheduleRepository.flush();

        // FASE B: asignar posiciones definitivas 1..N segun orden recibido
        for (int i = 0; i < orderedScheduleIds.size(); i++) {
            UUID id = orderedScheduleIds.get(i);
            OperationSchedule s = scheduleMap.get(id);
            s.setQueuePosition(i + 1);
            s.setUpdatedAt(now);
            operationScheduleRepository.save(s);
        }
        operationScheduleRepository.flush();
    }

    public boolean isQueueContinuous(UUID workstationId, LocalDate date, UUID shiftId) {
        List<OperationSchedule> activeQueue = operationScheduleRepository.findActiveQueue(workstationId, date, shiftId);
        for (int i = 0; i < activeQueue.size(); i++) {
            if (activeQueue.get(i).getQueuePosition() != i + 1) {
                return false;
            }
        }
        return true;
    }
}
