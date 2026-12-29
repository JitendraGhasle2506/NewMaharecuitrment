package com.maharecruitment.gov.in.recruitment.service.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.maharecruitment.gov.in.recruitment.dto.organization.EmployeeHierarchyNode;
import com.maharecruitment.gov.in.recruitment.dto.organization.EmployeeReportingType;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeHierarchyRepository;
import com.maharecruitment.gov.in.recruitment.repository.AdditionalChargeRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeHierarchyRepository.EmployeeRow;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeHierarchyRepository.ReportingRow;

class EmployeeHierarchyServiceTest {
    private final EmployeeHierarchyRepository repository = mock(EmployeeHierarchyRepository.class);
    private final AdditionalChargeRepository additionalCharges = mock(AdditionalChargeRepository.class);
    private final EmployeeHierarchyService service = new EmployeeHierarchyService(repository, additionalCharges);

    @Test
    void directoryIncludesSeparateTeamsAndEmployeesWithoutManagers() {
        setup(List.of(employee(1, "Manager", 10), employee(2, "Employee", 10),
                        employee(3, "Other manager", 20), employee(4, "Other report", 20)),
                List.of(mapping(2, 1L), mapping(4, 3L)));
        assertThat(service.directory()).containsExactly(
                new EmployeeHierarchyService.DirectoryEntry(2L, 1L, "Employee", null),
                new EmployeeHierarchyService.DirectoryEntry(1L, null, "Manager", null),
                new EmployeeHierarchyService.DirectoryEntry(3L, null, "Other manager", null),
                new EmployeeHierarchyService.DirectoryEntry(4L, 3L, "Other report", null));
    }

    @Test
    void reportingChainRunsFromTopManagerToEmployeeWithDirectPeersOnly() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Employee", 10),
                        employee(4, "Peer", 10), employee(5, "Subordinate", 10)),
                List.of(mapping(2, null), mapping(3, 2L), mapping(4, 2L), mapping(5, 3L)));
        var chain = service.reportingChain(3L, EmployeeReportingType.PRIMARY);
        assertThat(chain).extracting(EmployeeHierarchyService.ReportingChainMember::employeeId)
                .containsExactly(1L, 2L, 3L);
        assertThat(chain).extracting(EmployeeHierarchyService.ReportingChainMember::currentEmployee)
                .containsExactly(false, false, true);
        assertThat(chain.get(0).peers()).isEmpty();
        assertThat(chain.get(1).peers()).isEmpty();
        assertThat(chain.get(2).peers()).extracting(EmployeeHierarchyService.Peer::employeeName)
                .containsExactly("Peer");
        verify(repository).findActiveEmployees();
        verify(repository).findReportingRelationships("PRIMARY");
    }

    @Test
    void reportingChainCutsCyclesAndDoesNotUseHistoricalOrUnavailableManagers() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Employee", 10)),
                List.of(mapping(1, 3L), mapping(2, 1L), mapping(3, 2L)));
        assertThat(service.reportingChain(3L, EmployeeReportingType.PRIMARY))
                .extracting(EmployeeHierarchyService.ReportingChainMember::employeeId).containsExactly(1L, 2L, 3L);
        setup(List.of(employee(1, "HOD", 10), employee(3, "Employee", 10)),
                List.of(mapping(3, 999L), mapping(3, 1L)));
        assertThat(service.reportingChain(3L, EmployeeReportingType.PRIMARY))
                .extracting(EmployeeHierarchyService.ReportingChainMember::employeeId).containsExactly(3L);
        assertThatThrownBy(() -> service.reportingChain(999L, EmployeeReportingType.PRIMARY))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void resolvesHodUserIdAndEmployeeManagerIdIntoRecursiveTree() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Developer", 10)),
                List.of(mapping(3, 2L), mapping(2, null)));
        EmployeeHierarchyNode root = tree(1, null, 0, 25, 3);
        assertThat(root.getEmployeeName()).isEqualTo("HOD");
        assertThat(root.getTotalSubordinates()).isEqualTo(2);
        assertThat(root.getChildren().getFirst().getTotalSubordinates()).isEqualTo(1);
        assertThat(root.getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(2L);
        assertThat(root.getChildren().getFirst().getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(3L);
        assertThat(root.getChildren().getFirst().getChildren().getFirst().isHasChildren()).isFalse();
        assertThat(root.getChildren().getFirst().getChildren().getFirst().getTotalSubordinates()).isZero();
        assertThat(root.getNextOffset()).isNull();
        assertThat(service.subordinateIds(1L, EmployeeReportingType.PRIMARY)).containsExactly(2L, 3L);
    }

    @Test
    void paginatesSiblingsAndAdvertisesUnloadedDescendants() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Alpha", 10), employee(3, "Beta", 10), employee(4, "Child", 10)),
                List.of(mapping(2, null), mapping(3, null), mapping(4, 2L)));
        EmployeeHierarchyNode first = tree(1, null, 0, 1, 1);
        assertThat(first.getTotalChildren()).isEqualTo(2);
        assertThat(first.getTotalSubordinates()).isEqualTo(3);
        assertThat(first.getNextOffset()).isEqualTo(1);
        assertThat(first.getChildren().getFirst().getChildren()).isEmpty();
        assertThat(first.getChildren().getFirst().isHasChildren()).isTrue();
        assertThat(first.getChildren().getFirst().getNextOffset()).isZero();
        assertThat(first.getChildren().getFirst().getTotalSubordinates()).isEqualTo(1);
        assertThat(tree(1, null, 1, 1, 1).getTotalSubordinates()).isEqualTo(3);
        assertThat(tree(1, null, 0, 1, 0).getTotalSubordinates()).isEqualTo(3);
        assertThat(tree(1, 2L, 0, 25, 1).getTotalSubordinates()).isEqualTo(1);
        assertThat(tree(1, null, 1, 1, 1).getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(3L);
        assertThat(tree(1, 2L, 0, 25, 1).getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(4L);
        assertThat(tree(1, null, Integer.MAX_VALUE, 25, 1).getChildren()).isEmpty();
    }

    @Test
    void cutsCircularAndSelfReportingRelationships() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Leaf", 10), employee(4, "Self", 10)),
                List.of(mapping(1, 3L), mapping(2, 1L), mapping(3, 2L), mapping(4, 4L)));
        EmployeeHierarchyNode root = tree(1, null, 0, 25, 8);
        assertThat(root.getTotalSubordinates()).isEqualTo(2);
        assertThat(root.getChildren().getFirst().getTotalSubordinates()).isEqualTo(1);
        assertThat(root.getChildren().getFirst().getChildren().getFirst().getChildren()).isEmpty();
        assertThat(root.getChildren().getFirst().getChildren().getFirst().getTotalSubordinates()).isZero();
        assertThat(service.search(1L, EmployeeReportingType.PRIMARY, null, null, "leaf").getFirst().path())
                .extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(1L, 2L, 3L);
    }

    @Test
    void newestAssignmentWinsWithoutFallingBackToAnOlderOrInactiveManager() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Leaf", 10)),
                List.of(mapping(3, 999L), mapping(3, 1L), mapping(2, null)));
        assertThat(tree(1, null, 0, 25, 8).getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(2L);
        assertThat(tree(1, null, 0, 25, 8).getTotalSubordinates()).isEqualTo(1);
        assertThatThrownBy(() -> tree(1, 999L, 0, 25, 1)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> tree(999, null, 0, 25, 1)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void filtersKeepAncestorPathAndSearchesUnloadedEmployeesByCode() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Developer", 20), employee(4, "Other", 10)),
                List.of(mapping(2, null), mapping(3, 2L), mapping(4, null)));
        EmployeeHierarchyNode filtered = service.tree(1L, null, EmployeeReportingType.PRIMARY, 20L, 30L, 0, 25, 1);
        assertThat(filtered.isFilterMatch()).isFalse();
        assertThat(filtered.getTotalSubordinates()).isEqualTo(2);
        assertThat(filtered.getChildren().getFirst().getTotalSubordinates()).isEqualTo(1);
        assertThat(filtered.getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(2L);
        var result = service.search(1L, EmployeeReportingType.PRIMARY, 20L, 30L, "EMP3");
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().path()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(1L, 2L, 3L);
        assertThat(result.getFirst().path()).extracting(EmployeeHierarchyNode::getTotalSubordinates).containsExactly(2, 1, 0);
        assertThat(service.search(1L, EmployeeReportingType.PRIMARY, 20L, null, "Manager")).isEmpty();
        assertThat(service.tree(1L, null, EmployeeReportingType.PRIMARY, 99L, null, 0, 25, 1).isHasChildren()).isFalse();
        assertThat(service.tree(1L, null, EmployeeReportingType.PRIMARY, 99L, null, 0, 25, 1).getTotalSubordinates()).isZero();
    }

    @Test
    void reportingTypesAreIsolatedAndInputsAreBounded() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10)), List.of(mapping(2, null)));
        when(repository.findReportingRelationships("PROJECT")).thenReturn(List.of());
        EmployeeHierarchyNode project = service.tree(1L, null, EmployeeReportingType.PROJECT, null, null, 0, 25, 1);
        assertThat(project.getChildren()).isEmpty();
        assertThat(project.getTotalSubordinates()).isZero();
        verify(repository).findReportingRelationships("PROJECT");
        assertThatThrownBy(() -> tree(1, null, -1, 25, 1)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> tree(1, null, 0, 101, 1)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> tree(1, null, 0, 25, 9)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.search(1L, EmployeeReportingType.PRIMARY, null, null, "a"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void supportsVeryDeepTreesWithoutRecursiveStackGrowth() {
        List<EmployeeRow> employees = new ArrayList<>();
        List<ReportingRow> mappings = new ArrayList<>();
        for (int id = 1; id <= 2000; id++) {
            employees.add(employee(id, "Person " + id, 10));
            if (id > 1) mappings.add(mapping(id, (long) id - 1));
        }
        setup(employees, mappings);
        assertThat(tree(1, null, 0, 25, 0).getTotalSubordinates()).isEqualTo(1999);
        assertThat(tree(1, 1999L, 0, 25, 1).getTotalSubordinates()).isEqualTo(1);
        assertThat(tree(1, 1999L, 0, 25, 1).getChildren().getFirst().getEmployeeId()).isEqualTo(2000L);
        assertThat(service.search(1L, EmployeeReportingType.PRIMARY, null, null, "EMP2000").getFirst().path()).hasSize(2000);
    }

    @Test
    void capsBroadRecursiveResponsesAndLeavesContinuationCursors() {
        List<EmployeeRow> employees = new ArrayList<>();
        List<ReportingRow> mappings = new ArrayList<>();
        employees.add(employee(1, "HOD", 10));
        for (int id = 2; id <= 1101; id++) {
            employees.add(employee(id, "Person " + id, 10));
            mappings.add(mapping(id, id <= 101 ? 1L : 2L + (id - 102) / 10));
        }
        setup(employees, mappings);
        EmployeeHierarchyNode root = tree(1, null, 0, 100, 8);
        int count = 1 + root.getChildren().size() + root.getChildren().stream().mapToInt(n -> n.getChildren().size()).sum();
        assertThat(count).isEqualTo(500);
        assertThat(root.getTotalSubordinates()).isEqualTo(1100);
        assertThat(root.getChildren()).allSatisfy(node -> assertThat(node.getTotalSubordinates()).isEqualTo(10));
        assertThat(root.getChildren()).anyMatch(node -> node.getNextOffset() != null);
    }

    @Test
    void totalsExcludeUnavailableEmployeesAndDisconnectedBranches() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Manager", 10), employee(3, "Disconnected", 10)),
                List.of(mapping(2, null), mapping(99, 2L), mapping(3, 99L)));
        EmployeeHierarchyNode root = tree(1, null, 0, 25, 1);
        assertThat(root.getTotalSubordinates()).isEqualTo(1);
        assertThat(root.getChildren().getFirst().getTotalSubordinates()).isZero();
    }

    private EmployeeHierarchyNode tree(long root, Long node, int offset, int limit, int depth) {
        return service.tree(root, node, EmployeeReportingType.PRIMARY, null, null, offset, limit, depth);
    }

    @Test
    void activeChargeMovesTheCapturedBranchAndRevocationRestoresPrimaryReporting() {
        setup(List.of(employee(1, "Original", 10), employee(2, "Acting", 10), employee(3, "Report", 10),
                        employee(4, "Descendant", 10), employee(5, "Other cell report", 20)),
                List.of(mapping(3, 1L), mapping(4, 3L), mapping(5, 1L)));
        var override = mock(AdditionalChargeRepository.TeamOverride.class);
        when(override.getEmployeeId()).thenReturn(3L);
        when(override.getManagerEmployeeId()).thenReturn(2L);
        when(additionalCharges.activeTeamOverrides(java.time.LocalDate.now())).thenReturn(List.of(override));
        var label = mock(AdditionalChargeRepository.ChargeLabel.class);
        when(label.getEmployeeId()).thenReturn(2L);
        when(label.getPosition()).thenReturn("ROLE_HOD");
        when(label.getReplacedName()).thenReturn("Original");
        when(label.getCellName()).thenReturn("All cells");
        when(additionalCharges.activeChargeLabels(java.time.LocalDate.now())).thenReturn(List.of(label));
        assertThat(tree(2, null, 0, 25, 3).getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(3L);
        assertThat(tree(2, null, 0, 25, 3).getAdditionalCharges()).containsExactly("ROLE_HOD · Covering Original · All cells");
        assertThat(tree(2, null, 0, 25, 3).getChildren().getFirst().isAdditionalChargeReporting()).isTrue();
        assertThat(tree(2, null, 0, 25, 3).getTotalSubordinates()).isEqualTo(2);
        assertThat(tree(1, null, 0, 25, 3).getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(5L);
        assertThat(service.options().hods()).extracting(EmployeeHierarchyService.Option::id).contains(2L);
        var chain = service.reportingChain(3L, EmployeeReportingType.PRIMARY);
        assertThat(chain.getFirst().additionalCharges()).containsExactly("ROLE_HOD · Covering Original · All cells");
        assertThat(chain.getLast().additionalChargeReporting()).isTrue();
        when(additionalCharges.activeTeamOverrides(java.time.LocalDate.now())).thenReturn(List.of());
        when(additionalCharges.activeChargeLabels(java.time.LocalDate.now())).thenReturn(List.of());
        assertThat(tree(2, null, 0, 25, 3).getAdditionalCharges()).isEmpty();
        assertThat(tree(2, null, 0, 25, 3).getTotalSubordinates()).isZero();
        assertThat(tree(1, null, 0, 25, 3).getTotalSubordinates()).isEqualTo(3);
    }

    @Test
    void activeChargeIsVisibleEvenWhenItDoesNotHaveAReplacementTeam() {
        setup(List.of(employee(1, "HOD", 10), employee(2, "Additional charge holder", 10)), List.of());
        var label = mock(AdditionalChargeRepository.ChargeLabel.class);
        when(label.getEmployeeId()).thenReturn(2L);
        when(label.getPosition()).thenReturn("ROLE_CTO");
        when(label.getCellName()).thenReturn("All cells");
        when(additionalCharges.activeChargeLabels(java.time.LocalDate.now())).thenReturn(List.of(label));
        assertThat(tree(2, null, 0, 25, 1).getAdditionalCharges()).containsExactly("ROLE_CTO · All cells");
        assertThat(tree(2, null, 0, 25, 1).isAdditionalChargeReporting()).isFalse();
        assertThat(service.options().hods()).extracting(EmployeeHierarchyService.Option::id).contains(2L);
    }

    @Test
    void employeeCoveringAnAncestorCannotBecomeTheirOwnAncestor() {
        setup(List.of(employee(1, "Original", 10), employee(2, "Manager", 10), employee(3, "Acting employee", 10)),
                List.of(mapping(2, 1L), mapping(3, 2L)));
        var override = mock(AdditionalChargeRepository.TeamOverride.class);
        when(override.getEmployeeId()).thenReturn(2L);
        when(override.getManagerEmployeeId()).thenReturn(3L);
        when(additionalCharges.activeTeamOverrides(java.time.LocalDate.now())).thenReturn(List.of(override));
        assertThat(tree(3, null, 0, 25, 8).getChildren()).extracting(EmployeeHierarchyNode::getEmployeeId).containsExactly(2L);
        assertThat(service.reportingChain(3L, EmployeeReportingType.PRIMARY))
                .extracting(EmployeeHierarchyService.ReportingChainMember::employeeId).containsExactly(3L);
        assertThat(tree(3, null, 0, 25, 8).getTotalSubordinates()).isEqualTo(1);
    }

    private void setup(List<EmployeeRow> employees, List<ReportingRow> mappings) {
        when(repository.findActiveEmployees()).thenReturn(employees);
        when(repository.findReportingRelationships("PRIMARY")).thenReturn(mappings);
    }

    private EmployeeRow employee(long id, String name, long department) {
        EmployeeRow employee = mock(EmployeeRow.class);
        when(employee.getEmployeeId()).thenReturn(id);
        when(employee.getUserId()).thenReturn(id + 100);
        when(employee.getEmployeeName()).thenReturn(name);
        when(employee.getEmployeeCode()).thenReturn("EMP" + id);
        when(employee.getDepartmentId()).thenReturn(department);
        when(employee.getDesignationId()).thenReturn(30L);
        when(employee.getHod()).thenReturn(id == 1);
        return employee;
    }

    private ReportingRow mapping(long child, Long parent) {
        ReportingRow mapping = mock(ReportingRow.class);
        when(mapping.getEmployeeId()).thenReturn(child);
        when(mapping.getManagerEmployeeId()).thenReturn(parent);
        when(mapping.getHodUserId()).thenReturn(101L);
        return mapping;
    }
}
