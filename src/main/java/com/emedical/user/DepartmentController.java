package com.emedical.user;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/departments")
public class DepartmentController {

    private final DepartmentRepository departmentRepository;

    public DepartmentController(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    @GetMapping
    public List<DepartmentDto> list() {
        return departmentRepository.findAll(Sort.by("id"))
                .stream()
                .map(department -> new DepartmentDto(department.getId(), department.getName()))
                .toList();
    }

    public record DepartmentDto(Long id, String name) {
    }
}
