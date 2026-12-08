package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.sig.application.command.CreateWasteTypeCommand;
import com.mecapro.mes.sig.application.command.RecordWasteCommand;
import com.mecapro.mes.sig.application.command.UpdateWasteTypeCommand;
import com.mecapro.mes.sig.application.dto.SigWasteRecordDto;
import com.mecapro.mes.sig.application.dto.SigWasteTypeDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigWasteRecord;
import com.mecapro.mes.sig.domain.SigWasteStatus;
import com.mecapro.mes.sig.domain.SigWasteType;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteRecordJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteRecordJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteTypeJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteTypeJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SigWasteApplicationServiceTest {

    @Mock private SigWasteTypeJpaRepository wasteTypeRepository;
    @Mock private SigWasteRecordJpaRepository wasteRecordRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private PlantRepository plantRepository;
    @Mock private AreaRepository areaRepository;
    @Mock private UserRepository userRepository;

    private final SigPersistenceMapper mapper = new SigPersistenceMapper();
    private final Instant fixedInstant = Instant.parse("2026-09-22T10:00:00Z");
    private final Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);

    private SigWasteApplicationService service;

    private UUID companyId;
    private UUID plantId;
    private UUID userId;
    private UUID typeId;

    private Company company;
    private Plant plant;
    private User user;
    private SigWasteTypeJpaEntity typeEntity;

    @BeforeEach
    void setUp() {
        service = new SigWasteApplicationService(
                wasteTypeRepository,
                wasteRecordRepository,
                mapper,
                companyRepository,
                plantRepository,
                areaRepository,
                userRepository,
                fixedClock
        );

        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        typeId = UUID.randomUUID();

        company = new Company(companyId, "ACME", "ACME Corp", "123456789", true, fixedInstant, fixedInstant);
        plant = new Plant(plantId, company, "PL01", "Main Plant", "Desc", "Loc",
                com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, fixedInstant, fixedInstant);
        user = new User(userId, company, null, "jdoe", "hash",
                com.mecapro.mes.identity.domain.UserStatus.ACTIVE, fixedInstant, fixedInstant);

        SigWasteType wasteType = SigWasteType.create(typeId, companyId, "OIL-USED", "Used Motor Oil", true, "KG", true);
        typeEntity = mapper.toJpaEntity(wasteType, fixedInstant, fixedInstant, 0L);
    }

    @Test
    @DisplayName("createWasteType should persist new waste type")
    void createWasteType_success() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(wasteTypeRepository.existsByCompanyIdAndCode(companyId, "OIL-USED")).thenReturn(false);
        when(wasteTypeRepository.save(any(SigWasteTypeJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateWasteTypeCommand cmd = new CreateWasteTypeCommand(companyId, "OIL-USED", "Used Motor Oil", true, "KG", true);
        SigWasteTypeDto dto = service.createWasteType(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.code()).isEqualTo("OIL-USED");
        assertThat(dto.unitOfMeasure()).isEqualTo("KG");
        assertThat(dto.hazardous()).isTrue();
    }

    @Test
    @DisplayName("createWasteType should throw conflict if code already exists for company")
    void createWasteType_duplicateCode_throws() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(wasteTypeRepository.existsByCompanyIdAndCode(companyId, "OIL-USED")).thenReturn(true);

        CreateWasteTypeCommand cmd = new CreateWasteTypeCommand(companyId, "OIL-USED", "Used Motor Oil", true, "KG", true);
        assertThatThrownBy(() -> service.createWasteType(cmd))
                .isInstanceOf(SigConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("updateWasteType updates name and hazardous while unitOfMeasure remains strictly immutable")
    void updateWasteType_success_uomRemainsImmutable() {
        when(wasteTypeRepository.findById(typeId)).thenReturn(Optional.of(typeEntity));
        when(wasteTypeRepository.save(any(SigWasteTypeJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateWasteTypeCommand cmd = new UpdateWasteTypeCommand(typeId, "Refined Used Motor Oil", true, true);
        SigWasteTypeDto dto = service.updateWasteType(cmd);

        assertThat(dto.name()).isEqualTo("Refined Used Motor Oil");
        assertThat(dto.unitOfMeasure()).isEqualTo("KG"); // UOM preserved
    }

    @Test
    @DisplayName("recordWaste persists record with GENERATED status and server clock timestamp")
    void recordWaste_success() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(plantRepository.findById(plantId)).thenReturn(Optional.of(plant));
        when(wasteTypeRepository.findById(typeId)).thenReturn(Optional.of(typeEntity));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(wasteRecordRepository.save(any(SigWasteRecordJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        RecordWasteCommand cmd = new RecordWasteCommand(
                companyId, plantId, null, typeId, BigDecimal.valueOf(150.5), userId, "Maintenance batch"
        );

        SigWasteRecordDto dto = service.recordWaste(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.status()).isEqualTo(SigWasteStatus.GENERATED);
        assertThat(dto.recordedAt()).isEqualTo(fixedInstant);
        assertThat(dto.quantity()).isEqualByComparingTo(BigDecimal.valueOf(150.5));
    }

    @Test
    @DisplayName("recordWaste fails if waste type is inactive")
    void recordWaste_inactiveWasteType_throws() {
        SigWasteType inactiveType = SigWasteType.create(typeId, companyId, "OLD", "Old Waste", false, "KG", false);
        SigWasteTypeJpaEntity inactiveEntity = mapper.toJpaEntity(inactiveType, fixedInstant, fixedInstant, 0L);

        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(plantRepository.findById(plantId)).thenReturn(Optional.of(plant));
        when(wasteTypeRepository.findById(typeId)).thenReturn(Optional.of(inactiveEntity));

        RecordWasteCommand cmd = new RecordWasteCommand(
                companyId, plantId, null, typeId, BigDecimal.valueOf(50), userId, null
        );

        assertThatThrownBy(() -> service.recordWaste(cmd))
                .isInstanceOf(SigValidationException.class)
                .hasMessageContaining("is inactive");
    }

    @Test
    @DisplayName("disposeWaste transitions GENERATED to DISPOSED with server timestamp")
    void disposeWaste_success() {
        UUID recordId = UUID.randomUUID();
        SigWasteRecord record = SigWasteRecord.create(
                recordId, companyId, plantId, null, typeId, BigDecimal.valueOf(100),
                fixedInstant.minusSeconds(3600), userId, null
        );
        SigWasteRecordJpaEntity entity = mapper.toJpaEntity(record, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(wasteRecordRepository.findById(recordId)).thenReturn(Optional.of(entity));
        when(wasteRecordRepository.save(any(SigWasteRecordJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigWasteRecordDto dto = service.disposeWaste(recordId, userId);

        assertThat(dto.status()).isEqualTo(SigWasteStatus.DISPOSED);
        assertThat(dto.disposedAt()).isEqualTo(fixedInstant);
        assertThat(dto.disposedByUserId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("cancelWaste transitions GENERATED to CANCELLED with reason and server timestamp")
    void cancelWaste_success() {
        UUID recordId = UUID.randomUUID();
        SigWasteRecord record = SigWasteRecord.create(
                recordId, companyId, plantId, null, typeId, BigDecimal.valueOf(100),
                fixedInstant.minusSeconds(3600), userId, null
        );
        SigWasteRecordJpaEntity entity = mapper.toJpaEntity(record, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(wasteRecordRepository.findById(recordId)).thenReturn(Optional.of(entity));
        when(wasteRecordRepository.save(any(SigWasteRecordJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigWasteRecordDto dto = service.cancelWaste(recordId, userId, "Scale calibration error");

        assertThat(dto.status()).isEqualTo(SigWasteStatus.CANCELLED);
        assertThat(dto.cancelledAt()).isEqualTo(fixedInstant);
        assertThat(dto.cancellationReason()).isEqualTo("Scale calibration error");
    }
}
