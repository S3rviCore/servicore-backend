package com.servicore.web.dtos.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class WorkOrderStatusRequestDTO {

    @NotNull(message = "El ID del estado es requerido.")
    @Positive(message = "El ID del estado debe ser positivo.")
    private Long workOrderStatusId;

    public Long getWorkOrderStatusId() { return workOrderStatusId; }
    public void setWorkOrderStatusId(Long workOrderStatusId) { this.workOrderStatusId = workOrderStatusId; }
}