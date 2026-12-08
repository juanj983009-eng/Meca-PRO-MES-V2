package com.mecapro.mes.organization.domain;

public enum WorkstationType {
    MAQUINA_CNC,
    MAQUINA_CONVENCIONAL,
    BANCO_HIDRAULICO,
    PUESTO_ACABADO,
    INSPECCION_CALIDAD,
    OTRO;

    public boolean isMachineDependent() {
        return this == MAQUINA_CNC || this == MAQUINA_CONVENCIONAL;
    }
}
