package com.maharecruitment.gov.in.web.controller.employee;

import java.security.Principal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.asset.repository.AssetAllocationRepository;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

/** Read-only view of the assets mapped to the signed-in employee. */
@Controller
@RequestMapping("/employee/my-assets")
@PreAuthorize("hasAuthority('ROLE_EMPLOYEE')")
public class EmployeeMyAssetsController {

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final AssetAllocationRepository allocations;

    public EmployeeMyAssetsController(UserRepository userRepository, EmployeeRepository employeeRepository,
            AssetAllocationRepository allocations) {
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
        this.allocations = allocations;
    }

    @GetMapping
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public String myAssets(Principal principal, Model model) {
        EmployeeEntity employee = userRepository.findByEmailIgnoreCaseAndActiveTrue(principal.getName())
                .flatMap(user -> employeeRepository.findDetailedByUserId(user.getId()))
                .orElse(null);
        if (employee == null) {
            model.addAttribute("errorMessage", "Employee profile not found.");
            return "employee/profile-unavailable";
        }
        var all = allocations.findByEmployee_EmployeeIdOrderByAllocatedDateDescIdDesc(employee.getEmployeeId());
        model.addAttribute("currentAssets", all.stream()
                .filter(a -> "ASSIGNED".equals(a.getAllocationStatus()) || "PENDING_RETURN".equals(a.getAllocationStatus()))
                .toList());
        model.addAttribute("pastAssets", all.stream()
                .filter(a -> !"ASSIGNED".equals(a.getAllocationStatus()) && !"PENDING_RETURN".equals(a.getAllocationStatus()))
                .toList());
        return "employee/my-assets";
    }
}
