package com.servicore.web.dtos.response;

public class WorkOrderStatusResponseDTO {
    
    private final Long id;
    private final String name;

    public WorkOrderStatusResponseDTO(Long id, String name) {
        this.id = id;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

}
