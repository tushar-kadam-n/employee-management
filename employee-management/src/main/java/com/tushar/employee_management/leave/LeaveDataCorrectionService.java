package com.tushar.employee_management.leave;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Merges legacy short-name leave types without losing request history or used days. */
@Service
public class LeaveDataCorrectionService {
    private static final double EPSILON = 0.000001;
    private final LeaveTypeRepository types;
    private final LeaveBalanceRepository balances;
    private final LeaveRequestRepository requests;

    public LeaveDataCorrectionService(LeaveTypeRepository types, LeaveBalanceRepository balances,
            LeaveRequestRepository requests) {
        this.types = types;
        this.balances = balances;
        this.requests = requests;
    }

    @Transactional
    public void consolidateLegacyTypes() {
        List<LeaveType> allTypes = types.findAll();
        List<LeaveBalance> allBalances = balances.findAll();
        List<LeaveRequest> allRequests = requests.findAll();
        Map<String, List<LeaveType>> categories = new HashMap<>();
        for (LeaveType type : allTypes) {
            String category = category(type.getName());
            if (category != null) categories.computeIfAbsent(category, ignored -> new ArrayList<>()).add(type);
        }

        for (String canonicalName : List.of("Casual Leave", "Sick Leave", "Earned Leave")) {
            List<LeaveType> categoryTypes = categories.getOrDefault(canonicalName, List.of());
            if (categoryTypes.isEmpty()) continue;
            LeaveType canonical = categoryTypes.stream()
                    .filter(type -> type.getName().equalsIgnoreCase(canonicalName)).findFirst()
                    .orElse(categoryTypes.get(0));
            double allowance = canonical.getAnnualAllowance();
            for (LeaveType type : categoryTypes) {
                if (Math.abs(type.getAnnualAllowance() - allowance) > EPSILON) {
                    throw new IllegalStateException("Cannot merge " + canonicalName
                            + ": leave type aliases have different annual allowances.");
                }
            }

            Map<BalanceKey, List<LeaveBalance>> groups = new HashMap<>();
            for (LeaveBalance balance : allBalances) {
                if (categoryTypes.contains(balance.getLeaveType())) {
                    BalanceKey key = new BalanceKey(balance.getEmployee().getId(), balance.getLeaveYear());
                    groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(balance);
                }
            }
            Map<BalanceKey, Double> approvedDays = new HashMap<>();
            for (LeaveRequest request : allRequests) {
                if (request.getStatus() == LeaveStatus.APPROVED && categoryTypes.contains(request.getLeaveType())) {
                    BalanceKey key = new BalanceKey(request.getEmployee().getId(), request.getStartDate().getYear());
                    double days = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) + 1;
                    approvedDays.merge(key, days, Double::sum);
                }
            }

            for (Map.Entry<BalanceKey, List<LeaveBalance>> entry : groups.entrySet()) {
                BalanceKey key = entry.getKey();
                List<LeaveBalance> rows = entry.getValue();
                double recordedUsed = rows.stream().mapToDouble(LeaveBalance::getUsed).sum();
                double approved = approvedDays.getOrDefault(key, 0d);
                if (Math.abs(recordedUsed - approved) > EPSILON) {
                    throw new IllegalStateException("Cannot merge " + canonicalName + " balances for employee "
                            + key.employeeId() + " in " + key.year() + ": recorded used days do not match approved leave history.");
                }
                for (LeaveBalance row : rows) {
                    if (Math.abs(row.getEntitled() - allowance) > EPSILON) {
                        throw new IllegalStateException("Cannot merge " + canonicalName + " balances for employee "
                                + key.employeeId() + " in " + key.year() + ": entitlement differs from the leave policy.");
                    }
                }
            }

            // Move historical requests before deleting aliases. Statuses, dates, reasons and decisions remain intact.
            for (LeaveRequest request : allRequests) {
                if (categoryTypes.contains(request.getLeaveType()) && request.getLeaveType() != canonical) {
                    request.setLeaveType(canonical);
                }
            }
            requests.saveAll(allRequests);
            requests.flush();

            List<LeaveType> aliases = categoryTypes.stream().filter(type -> type != canonical).toList();
            for (BalanceKey key : approvedDays.keySet()) groups.computeIfAbsent(key, ignored -> new ArrayList<>());
            for (Map.Entry<BalanceKey, List<LeaveBalance>> entry : groups.entrySet()) {
                List<LeaveBalance> rows = entry.getValue();
                LeaveBalance keep = rows.stream().filter(row -> row.getLeaveType() == canonical).findFirst()
                        .orElse(rows.isEmpty() ? null : rows.get(0));
                if (rows.size() > 1) {
                    LeaveBalance retained = keep;
                    List<LeaveBalance> remove = rows.stream().filter(row -> row != retained).toList();
                    balances.deleteAll(remove);
                    balances.flush();
                }
                if (keep == null) {
                    keep = new LeaveBalance();
                    keep.setEmployee(rows.isEmpty() ? null : rows.get(0).getEmployee());
                }
                if (keep.getEmployee() == null) {
                    // An approved request without a prior balance is repairable from its valid employee relation.
                    var employee = allRequests.stream().filter(request -> request.getEmployee().getId().equals(entry.getKey().employeeId()))
                            .map(LeaveRequest::getEmployee).findFirst().orElseThrow();
                    keep.setEmployee(employee);
                }
                keep.setLeaveType(canonical);
                keep.setLeaveYear(entry.getKey().year());
                keep.setEntitled(allowance);
                keep.setUsed(approvedDays.getOrDefault(entry.getKey(), 0d));
                balances.save(keep);
            }
            balances.flush();
            aliases.forEach(types::delete);
            types.flush();
        }
    }

    private String category(String name) {
        if (name == null) return null;
        String normalized = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        return switch (normalized) {
            case "casual", "casualleave", "cl" -> "Casual Leave";
            case "sick", "sickleave", "sl" -> "Sick Leave";
            case "earned", "earnedleave", "el" -> "Earned Leave";
            default -> null;
        };
    }

    private record BalanceKey(Long employeeId, int year) { }
}
