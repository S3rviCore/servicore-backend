package com.servicore.web.services;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.servicore.web.dtos.request.CustomerRequestDTO;
import com.servicore.web.dtos.response.CustomerResponseDTO;
import com.servicore.web.exceptions.ResourceNotFoundException;
import com.servicore.web.models.Company;
import com.servicore.web.models.Country;
import com.servicore.web.models.Customer;
import com.servicore.web.models.Departament;
import com.servicore.web.models.Municipality;
import com.servicore.web.repositories.CompanyRepository;
import com.servicore.web.repositories.CountryRepository;
import com.servicore.web.repositories.CustomerRepository;
import com.servicore.web.repositories.DepartamentRepository;
import com.servicore.web.repositories.MunicipalityRepository;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CompanyRepository companyRepository;
    private final CountryRepository countryRepository;
    private final DepartamentRepository departamentRepository;
    private final MunicipalityRepository municipalityRepository;

    public CustomerService(
        CustomerRepository customerRepository,
        CompanyRepository companyRepository,
        CountryRepository countryRepository,
        DepartamentRepository departamentRepository,
        MunicipalityRepository municipalityRepository
    ) {
        this.customerRepository = customerRepository;
        this.companyRepository = companyRepository;
        this.countryRepository = countryRepository;
        this.departamentRepository = departamentRepository;
        this.municipalityRepository = municipalityRepository;
    }

    @Transactional(readOnly = true)
    public List<CustomerResponseDTO> getAllCustomers() {
        return customerRepository.findAll().stream().map(this::toResponseDTO).toList();
    }

    @Transactional(readOnly = true)
    public List<CustomerResponseDTO> getAllCustomersByCompanyId(Long companyId) {
        return customerRepository.findByCompany_Id(companyId).stream().map(this::toResponseDTO).toList();
    }

    @Transactional
    public CustomerResponseDTO createCustomer(CustomerRequestDTO dto) {

        Company company = companyRepository.findById(dto.getCompanyId())
            .orElseThrow(() -> new ResourceNotFoundException("Compania no encontrada."));

        if (customerRepository.existsByEmail(dto.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya esta registrado.");
        }

        Country country = findCountry(dto.getCountryId());
        Departament departament = findDepartament(dto.getDepartamentId(), country.getId());
        Municipality municipality = findMunicipality(dto.getMunicipalityId(), departament.getId());

        Customer customer = new Customer(
            company,
            dto.getName(),
            dto.getLastName(),
            dto.getPhone(),
            dto.getEmail(),
            country,
            dto.getAddress(),
            dto.getStatus()
        );
        customer.setDepartament(departament);
        customer.setMunicipality(municipality);

        return toResponseDTO(customerRepository.save(customer));
    }

    @Transactional
    public CustomerResponseDTO updateCustomer(Long customerId, CustomerRequestDTO dto) {

        Customer customer = customerRepository.findById(customerId)
            .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado."));

        if (!customer.getCompany().getId().equals(dto.getCompanyId())) {
            throw new ResourceNotFoundException("Cliente no encontrado.");
        }

        if (!customer.getEmail().equalsIgnoreCase(dto.getEmail())
                && customerRepository.existsByEmail(dto.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya esta registrado.");
        }

        Country country = findCountry(dto.getCountryId());
        Departament departament = findDepartament(dto.getDepartamentId(), country.getId());
        Municipality municipality = findMunicipality(dto.getMunicipalityId(), departament.getId());

        customer.setName(dto.getName());
        customer.setLastName(dto.getLastName());
        customer.setPhone(dto.getPhone());
        customer.setEmail(dto.getEmail());
        customer.setCountry(country);
        customer.setDepartament(departament);
        customer.setMunicipality(municipality);
        customer.setAddress(dto.getAddress());
        customer.setStatus(dto.getStatus());

        return toResponseDTO(customer);
    }

    private Country findCountry(Long id) {
        return countryRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Pais no encontrado."));
    }

    private Departament findDepartament(Long id, Long countryId) {
        return departamentRepository.findByIdAndCountryId(id, countryId)
            .orElseThrow(() -> new ResourceNotFoundException("El departamento no pertenece al pais seleccionado."));
    }

    private Municipality findMunicipality(Long id, Long departamentId) {
        return municipalityRepository.findByIdAndDepartamentId(id, departamentId)
            .orElseThrow(() -> new ResourceNotFoundException("El municipio no pertenece al departamento seleccionado."));
    }

    public CustomerResponseDTO toResponseDTO(Customer customer) {
        Departament departament = customer.getDepartament();
        Municipality municipality = customer.getMunicipality();

        return new CustomerResponseDTO(
            customer.getCompany().getId(),
            customer.getCompany().getName(),
            customer.getId(),
            customer.getName(),
            customer.getLastName(),
            customer.getPhone(),
            customer.getEmail(),
            customer.getCountry().getId(),
            customer.getCountry().getName(),
            departament != null ? departament.getId() : null,
            departament != null ? departament.getName() : null,
            municipality != null ? municipality.getId() : null,
            municipality != null ? municipality.getName() : null,
            customer.getAddress(),
            Boolean.TRUE.equals(customer.getStatus())
        );
    }

}