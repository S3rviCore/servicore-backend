package com.servicore.web.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.servicore.web.dtos.request.WorkOrderRequestDTO;
import com.servicore.web.dtos.request.WorkOrderTechnicianToolRequestDTO;
import com.servicore.web.dtos.request.WorkOrderTechnicianRequestDTO;
import com.servicore.web.dtos.response.WorkOrderResponseDTO;
import com.servicore.web.dtos.response.WorkOrderTechnicianResponseDTO;
import com.servicore.web.dtos.response.WorkOrderTechnicianToolResponseDTO;
import com.servicore.web.enums.TechnicianRole;
import com.servicore.web.exceptions.ResourceNotFoundException;
import com.servicore.web.models.Company;
import com.servicore.web.models.Customer;
import com.servicore.web.models.Priority;
import com.servicore.web.models.ServiceModel;
import com.servicore.web.models.Technician;
import com.servicore.web.models.Tool;
import com.servicore.web.models.WorkOrder;
import com.servicore.web.models.WorkOrderStatus;
import com.servicore.web.models.WorkOrderTechnician;
import com.servicore.web.models.WorkOrderTechnicianTool;
import com.servicore.web.repositories.CompanyRepository;
import com.servicore.web.repositories.CustomerRepository;
import com.servicore.web.repositories.PriorityRepository;
import com.servicore.web.repositories.ServiceRepository;
import com.servicore.web.repositories.TechnicianRepository;
import com.servicore.web.repositories.ToolRepository;
import com.servicore.web.repositories.WorkOrderRepository;
import com.servicore.web.repositories.WorkOrderStatusRepository;
import com.servicore.web.repositories.WorkOrderTechnicianToolRepository;
import com.servicore.web.repositories.WorkOrderTechnicinaRepository;

@Service 
public class WorkOrderService {
    
    private final WorkOrderRepository workOrderRepository;
    private final CompanyRepository companyRepository;
    private final CustomerRepository customerRepository;
    private final ServiceRepository serviceRepository;
    private final PriorityRepository priorityRepository;
    private final WorkOrderStatusRepository workOrderStatusRepository;
    private final TechnicianRepository technicianRepository;
    private final WorkOrderTechnicinaRepository workOrderTechnicianRepository;
    private final ToolRepository toolRepository;
    private final WorkOrderTechnicianToolRepository workOrderTechnicianToolRepository;

    public WorkOrderService(
        WorkOrderRepository workOrderRepository,
        CompanyRepository companyRepository,
        CustomerRepository customerRepository,
        ServiceRepository serviceRepository,
        PriorityRepository priorityRepository,
        WorkOrderStatusRepository workOrderStatusRepository,
        TechnicianRepository technicianRepository,
        WorkOrderTechnicinaRepository workOrderTechnicianRepository,
        ToolRepository toolRepository,
        WorkOrderTechnicianToolRepository workOrderTechnicianToolRepository
    ) {
        this.workOrderRepository = workOrderRepository;
        this.companyRepository = companyRepository;
        this.customerRepository = customerRepository;
        this.serviceRepository = serviceRepository;
        this.priorityRepository = priorityRepository;
        this.workOrderStatusRepository = workOrderStatusRepository;
        this.technicianRepository = technicianRepository;
        this.workOrderTechnicianRepository = workOrderTechnicianRepository;
        this.toolRepository = toolRepository;
        this.workOrderTechnicianToolRepository = workOrderTechnicianToolRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkOrderResponseDTO> getWorkOrdersByCompanyId(Long companyId) {

        return workOrderRepository
            .findByCompany_Id(companyId)
            .stream()
            .map(this::toResponseDTO)
            .toList();

    }

    @Transactional
    public WorkOrderResponseDTO createWorkOrder(WorkOrderRequestDTO dto) {

        Company company = companyRepository
            .findById(dto.getCompanyId())
            .orElseThrow(() ->
                new ResourceNotFoundException("Compania no encontrada.")
            );

        Customer customer = customerRepository
            .findById(dto.getCustomerId())
            .orElseThrow(() ->
                new ResourceNotFoundException("Cliente no encontrado.")
            );

        ServiceModel service = serviceRepository
            .findById(dto.getServiceId())
            .orElseThrow(() ->
                new ResourceNotFoundException("Servicio no encontrado.")
            );

        Priority priority = priorityRepository
            .findById(dto.getPriorityId())
            .orElseThrow(() ->
                new ResourceNotFoundException("Prioridad no encontrada.")
            );  

        WorkOrderStatus workOrderStatus = workOrderStatusRepository
            .findById(dto.getWorkOrderStatusId())
            .orElseThrow(() -> 
                new ResourceNotFoundException("Estado de orden no encontrado.")
            );  

        String orderCode = generateWorkOrderCode(dto.getCompanyId());
        BigDecimal estimatedPrice = service.getBasePrice();
        BigDecimal finalPrice = estimatedPrice;

        WorkOrder workOrder = new WorkOrder(
            company, 
            orderCode, 
            customer, 
            service, 
            dto.getProgrammedDate(), 
            dto.getServiceAddress(), 
            dto.getProblemDescription(), 
            priority, 
            workOrderStatus, 
            estimatedPrice,
            finalPrice
        );

        WorkOrder saved = workOrderRepository.save(workOrder);

        assignTechnicians(saved, company, dto.getTechnicians());
        
        return toResponseDTO(saved);
    }

    @Transactional
    public WorkOrderResponseDTO updateStatus(Long workOrderId, Long companyId, Long statusId) {

        WorkOrder workOrder = findOrderOfCompany(workOrderId, companyId);

        WorkOrderStatus status = workOrderStatusRepository.findById(statusId)
            .orElseThrow(() -> new ResourceNotFoundException("Estado de orden no encontrado."));

        workOrder.setWorkOrderStatus(status);

        return toResponseDTO(workOrder);
    }

    @Transactional
    public WorkOrderResponseDTO updateWorkOrder(Long workOrderId, WorkOrderRequestDTO dto) {

        WorkOrder workOrder = findOrderOfCompany(workOrderId, dto.getCompanyId());

        Customer customer = customerRepository.findById(dto.getCustomerId())
            .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado."));

        ServiceModel service = serviceRepository.findById(dto.getServiceId())
            .orElseThrow(() -> new ResourceNotFoundException("Servicio no encontrado."));

        Priority priority = priorityRepository.findById(dto.getPriorityId())
            .orElseThrow(() -> new ResourceNotFoundException("Prioridad no encontrada."));

        WorkOrderStatus status = workOrderStatusRepository.findById(dto.getWorkOrderStatusId())
            .orElseThrow(() -> new ResourceNotFoundException("Estado de orden no encontrado."));

        workOrder.setCustomer(customer);
        workOrder.setService(service);
        workOrder.setProgrammedDate(dto.getProgrammedDate());
        workOrder.setServiceAddress(dto.getServiceAddress());
        workOrder.setProblemDescription(dto.getProblemDescription());
        workOrder.setPriority(priority);
        workOrder.setWorkOrderStatus(status);

        if (!sameTechnicians(workOrder.getId(), dto.getTechnicians())) {
            workOrderTechnicianToolRepository.deleteByWorkOrderTechnician_WorkOrder_Id(workOrder.getId());
            workOrderTechnicianRepository.deleteByWorkOrder_Id(workOrder.getId());
            workOrderTechnicianRepository.flush();
            assignTechnicians(workOrder, workOrder.getCompany(), dto.getTechnicians());
        }

        return toResponseDTO(workOrder);
    }

    private WorkOrder findOrderOfCompany(Long workOrderId, Long companyId) {
        WorkOrder workOrder = workOrderRepository.findById(workOrderId)
            .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada."));

        if (!workOrder.getCompany().getId().equals(companyId)) {
            throw new ResourceNotFoundException("Orden no encontrada.");
        }
        return workOrder;
    }

    private boolean sameTechnicians(Long workOrderId, List<WorkOrderTechnicianRequestDTO> requested) {
        java.util.Map<Long, TechnicianRole> current = new java.util.HashMap<>();
        workOrderTechnicianRepository.findByWorkOrder_Id(workOrderId)
            .forEach(a -> current.put(a.getTechnician().getId(), a.getRole()));

        java.util.Map<Long, TechnicianRole> incoming = new java.util.HashMap<>();
        requested.forEach(t -> incoming.put(t.getTechnicianId(), t.getTechnicianRole()));

        return current.equals(incoming);
    }


    private void assignTechnicians(
            WorkOrder workOrder,
            Company company,
            List<WorkOrderTechnicianRequestDTO> techniciansDTO) {

        Set<Long> assignedTechnicianIds = new HashSet<>();
        int leadTechniciansCount = 0;

        for (WorkOrderTechnicianRequestDTO technicianDTO : techniciansDTO) {

            Long technicianId = technicianDTO.getTechnicianId();

            if (!assignedTechnicianIds.add(technicianId)) {
                throw new IllegalArgumentException(
                    "Un técnico no puede asignarse dos veces a la misma orden."
                );
            }

            Technician technician = technicianRepository
                .findById(technicianId)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Técnico no encontrado: " + technicianId
                    )
                );

            if (!technician.getUser().getCompany().getId()
                    .equals(company.getId())) {
                throw new IllegalArgumentException(
                    "El técnico " + technicianId
                    + " no pertenece a la empresa de la orden."
                );
            }

            if (technicianDTO.getTechnicianRole()
                    == TechnicianRole.LEAD_TECHNICIAN) {
                leadTechniciansCount++;
            }

            WorkOrderTechnician assignment =
                workOrderTechnicianRepository.save(
                    new WorkOrderTechnician(
                        technician,
                        workOrder,
                        technicianDTO.getTechnicianRole()
                    )
                );

            if (technicianDTO.getTools() != null) {

                for (WorkOrderTechnicianToolRequestDTO toolDTO
                        : technicianDTO.getTools()) {

                    Tool tool = toolRepository
                        .findById(toolDTO.getToolId())
                        .orElseThrow(() ->
                            new ResourceNotFoundException(
                                "Herramienta no encontrada: "
                                + toolDTO.getToolId()
                            )
                        );

                    WorkOrderTechnicianTool toolAssignment =
                        new WorkOrderTechnicianTool(
                            assignment,
                            tool,
                            LocalDate.now(),
                            toolDTO.getConditionBefore()
                        );

                    workOrderTechnicianToolRepository.save(toolAssignment);
                }
            }
        }

        if (leadTechniciansCount != 1) {
            throw new IllegalArgumentException(
                "La orden debe tener exactamente un técnico principal."
            );
        }
    }


    public String generateWorkOrderCode(Long companyId) {

        int year = Year.now().getValue();
        String prefix = "SRV-" + year + "-";

        Optional<WorkOrder> lastOrder = workOrderRepository
        .findTopByCompany_IdAndOrderCodeStartingWithOrderByOrderCodeDesc(
            companyId,
            prefix
        );

        int nextNumber = lastOrder
        .map(order -> Integer.parseInt(
            order.getOrderCode().substring(prefix.length())
        ) + 1)
        .orElse(1);

        return String.format("%s%06d", prefix, nextNumber);

    }

    public WorkOrderResponseDTO toResponseDTO(WorkOrder workOrder) {

        List<WorkOrderTechnicianResponseDTO> technicians =
            workOrderTechnicianRepository
                .findByWorkOrder_Id(workOrder.getId())
                .stream()
                .map(assignment -> {

                    List<WorkOrderTechnicianToolResponseDTO> tools =
                        workOrderTechnicianToolRepository
                            .findByWorkOrderTechnician_Id(assignment.getId())
                            .stream()
                            .map(toolAssignment ->
                                new WorkOrderTechnicianToolResponseDTO(
                                    toolAssignment.getTool().getId(),
                                    toolAssignment.getTool().getName(),
                                    toolAssignment.getUsedAt(),
                                    toolAssignment.getConditionBefore(),
                                    toolAssignment.getConditionAfter()
                                )
                            )
                            .toList();

                    return new WorkOrderTechnicianResponseDTO(
                        assignment.getTechnician().getId(),
                        assignment.getTechnician().getUser().getName(),
                        assignment.getRole(),
                        tools
                    );
                })
                .toList();

        return new WorkOrderResponseDTO(
            workOrder.getId(),
            workOrder.getCompany().getId(),
            workOrder.getCompany().getName(),
            workOrder.getOrderCode(),
            workOrder.getCustomer().getId(),
            workOrder.getCustomer().getName(),
            workOrder.getCustomer().getLastName(),
            workOrder.getService().getId(),
            workOrder.getService().getName(),
            workOrder.getProgrammedDate(),
            workOrder.getServiceAddress(),
            workOrder.getProblemDescription(),
            workOrder.getPriority().getId(),
            workOrder.getPriority().getName(),
            workOrder.getWorkOrderStatus().getId(),
            workOrder.getWorkOrderStatus().getName(),
            workOrder.getEstimatedPrice(),
            workOrder.getFinalPrice(),
            workOrder.getFinishedAt(),
            technicians
        );
    }

}
