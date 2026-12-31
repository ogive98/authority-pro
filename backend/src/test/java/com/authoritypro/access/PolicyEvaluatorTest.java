package com.authoritypro.access;

import static com.authoritypro.platform.access.domain.Permission.ACCESS_MEMBERSHIP_MANAGE;
import static com.authoritypro.platform.access.domain.Permission.AUDIT_READ_TENANT;
import static com.authoritypro.platform.access.domain.Permission.TENANCY_SETTINGS_MANAGE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.access.application.PolicyEvaluator;
import com.authoritypro.platform.access.domain.AccessDecision;
import com.authoritypro.platform.access.domain.MembershipAssignment;
import com.authoritypro.platform.access.domain.MembershipSelection;
import com.authoritypro.platform.access.domain.Permission;
import com.authoritypro.platform.access.domain.PermissionEvaluator;
import com.authoritypro.platform.access.domain.PolicyDecision;
import com.authoritypro.platform.access.domain.PolicyOutcome;
import com.authoritypro.platform.access.domain.PolicyReason;
import com.authoritypro.platform.access.domain.RoleCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PolicyEvaluatorTest {
    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID OTHER_TENANT = UUID.randomUUID();
    private static final UUID COMPANY = UUID.randomUUID();
    private static final UUID SIBLING_COMPANY = UUID.randomUUID();
    private static final UUID SITE = UUID.randomUUID();
    private static final UUID OTHER_SITE = UUID.randomUUID();

    private final PermissionEvaluator permissions = new PermissionEvaluator(Map.of(
            RoleCode.TENANT_OWNER,
            EnumSet.allOf(Permission.class),
            RoleCode.TENANT_ADMIN,
            EnumSet.of(TENANCY_SETTINGS_MANAGE, ACCESS_MEMBERSHIP_MANAGE),
            RoleCode.TENANT_AUDITOR,
            EnumSet.of(AUDIT_READ_TENANT)));
    private final PolicyEvaluator evaluator = PolicyEvaluator.of(permissions);

    private static MembershipSelection selection(UUID tenant, UUID company, UUID site, int revision) {
        return new MembershipSelection(tenant, company, site, revision);
    }

    private static MembershipAssignment assignment(RoleCode role, UUID company, UUID site, int revision) {
        return new MembershipAssignment(TENANT, company, site, role, revision);
    }

    @Test
    void explicitGrantUnderPinnedSelectionAndRevisionAllows() {
        var selection = selection(TENANT, COMPANY, SITE, 7);
        var assignments = List.of(assignment(RoleCode.TENANT_ADMIN, COMPANY, SITE, 7));

        var decision = evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE);

        assertEquals(new PolicyDecision("1.0.0", 7, PolicyOutcome.ALLOW, PolicyReason.PERMITTED), decision);
        assertEquals(7, decision.authorizationRevision());
        assertEquals("1.0.0", decision.policyVersion());
    }

    @Test
    void denyByDefaultWhenRoleMissesTheExplicitPermissionOrNoRoleResolves() {
        var selection = selection(TENANT, COMPANY, null, 3);
        var admin = List.of(assignment(RoleCode.TENANT_ADMIN, null, null, 3));

        assertEquals(
                PolicyDecision.denied(3, PolicyReason.PERMISSION_DENIED),
                evaluator.decide(selection, admin, AUDIT_READ_TENANT));
        assertEquals(
                PolicyDecision.denied(3, PolicyReason.SCOPE_UNRESOLVED),
                evaluator.decide(selection, List.of(), TENANCY_SETTINGS_MANAGE));
    }

    @Test
    void staleForeignAndOutOfSubtreeAssignmentsCollapseIntoOneNonEnumeratingDenial() {
        var selection = selection(TENANT, COMPANY, SITE, 2);
        var stale = List.of(assignment(RoleCode.TENANT_OWNER, null, null, 1));
        var foreignTenant = List.of(new MembershipAssignment(OTHER_TENANT, null, null, RoleCode.TENANT_OWNER, 2));
        var foreignCompany = List.of(assignment(RoleCode.TENANT_OWNER, SIBLING_COMPANY, null, 2));
        var foreignSite = List.of(assignment(RoleCode.TENANT_OWNER, COMPANY, OTHER_SITE, 2));

        var expected = PolicyDecision.denied(2, PolicyReason.SCOPE_UNRESOLVED);
        for (List<MembershipAssignment> assignments : List.of(stale, foreignTenant, foreignCompany, foreignSite)) {
            var decision = evaluator.decide(selection, assignments, AUDIT_READ_TENANT);
            assertEquals(expected, decision);
            assertEquals(PolicyOutcome.DENY, decision.outcome());
            assertEquals(PolicyReason.SCOPE_UNRESOLVED, decision.reason());
        }
    }

    @Test
    void roleAbsentFromGrantCatalogueResolvesNoPermissionAndDeniesWithoutEnumeration() {
        var withoutOwner = new PermissionEvaluator(Map.of(RoleCode.TENANT_ADMIN, EnumSet.of(TENANCY_SETTINGS_MANAGE)));
        var evaluator = PolicyEvaluator.of(withoutOwner);
        var selection = selection(TENANT, null, null, 1);
        var assignments = List.of(assignment(RoleCode.TENANT_OWNER, null, null, 1));

        assertEquals(
                PolicyDecision.denied(1, PolicyReason.SCOPE_UNRESOLVED),
                evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE));
    }

    @Test
    void absentMalformedOrInvalidInputsDenyAndNeverAllow() {
        var selection = selection(TENANT, null, null, 4);
        var assignments = List.of(assignment(RoleCode.TENANT_OWNER, null, null, 4));
        var nullElement = new ArrayList<MembershipAssignment>();
        nullElement.add(null);

        assertEquals(
                PolicyDecision.denied(PolicyDecision.UNRESOLVED_REVISION, PolicyReason.INVALID_REQUEST),
                evaluator.decide(null, assignments, TENANCY_SETTINGS_MANAGE));
        assertEquals(
                PolicyDecision.denied(4, PolicyReason.INVALID_REQUEST),
                evaluator.decide(selection, null, TENANCY_SETTINGS_MANAGE));
        assertEquals(
                PolicyDecision.denied(4, PolicyReason.INVALID_REQUEST), evaluator.decide(selection, assignments, null));
        assertEquals(
                PolicyDecision.denied(4, PolicyReason.INVALID_REQUEST),
                evaluator.decide(selection, nullElement, TENANCY_SETTINGS_MANAGE));
        assertEquals(
                PolicyDecision.denied(4, PolicyReason.INVALID_REQUEST),
                evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE, null));
        assertTrue(evaluator
                        .decide(selection, assignments, TENANCY_SETTINGS_MANAGE)
                        .outcome()
                == PolicyOutcome.ALLOW);
    }

    @Test
    void anyContextualAttributeIsRefusedForVersionOneAndCannotGrant() {
        var selection = selection(TENANT, null, null, 5);
        var assignments = List.of(assignment(RoleCode.TENANT_OWNER, null, null, 5));

        assertEquals(
                PolicyDecision.permitted(5),
                evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE, Map.of()));
        assertEquals(
                PolicyDecision.denied(5, PolicyReason.CONTEXT_NOT_SUPPORTED),
                evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE, Map.of("department", "legal")));
        assertEquals(
                PolicyDecision.denied(5, PolicyReason.CONTEXT_NOT_SUPPORTED),
                evaluator.decide(selection, List.of(), TENANCY_SETTINGS_MANAGE, Map.of("device", "managed")));
    }

    @Test
    void decisionCarriesNoLabelsOrMetadataAndIsDeterministicOnEqualInputs() {
        var selection = selection(TENANT, COMPANY, SITE, 9);
        var assignments = List.of(assignment(RoleCode.TENANT_OWNER, COMPANY, null, 9));

        var first = evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE);
        var second = evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE);

        assertEquals(first, second);
        assertEquals(
                List.of("policyVersion", "authorizationRevision", "outcome", "reason"),
                Arrays.stream(PolicyDecision.class.getRecordComponents())
                        .map(component -> component.getName())
                        .toList());
        assertTrue(first.toString().indexOf(TENANT.toString()) < 0);
        assertEquals(Set.of(PolicyOutcome.ALLOW, PolicyOutcome.DENY), Set.of(PolicyOutcome.values()));
        assertEquals(
                Set.of(
                        PolicyReason.PERMITTED,
                        PolicyReason.INVALID_REQUEST,
                        PolicyReason.SCOPE_UNRESOLVED,
                        PolicyReason.PERMISSION_DENIED,
                        PolicyReason.CONTEXT_NOT_SUPPORTED),
                Set.of(PolicyReason.values()));
    }

    @Test
    void decisionInvariantsRejectUnsafeCombinations() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new PolicyDecision("2.0.0", 1, PolicyOutcome.DENY, PolicyReason.INVALID_REQUEST));
        assertThrows(
                IllegalArgumentException.class,
                () -> new PolicyDecision("1.0.0", -1, PolicyOutcome.DENY, PolicyReason.INVALID_REQUEST));
        assertThrows(
                IllegalArgumentException.class,
                () -> new PolicyDecision("1.0.0", 0, PolicyOutcome.ALLOW, PolicyReason.PERMITTED));
        assertThrows(
                IllegalArgumentException.class,
                () -> new PolicyDecision("1.0.0", 1, PolicyOutcome.DENY, PolicyReason.PERMITTED));
        assertThrows(
                IllegalArgumentException.class,
                () -> new PolicyDecision("1.0.0", 1, PolicyOutcome.ALLOW, PolicyReason.PERMISSION_DENIED));
        assertThrows(IllegalArgumentException.class, () -> PolicyDecision.denied(1, PolicyReason.PERMITTED));
        assertThrows(IllegalArgumentException.class, () -> new PolicyEvaluator((AccessDecision) null));
    }

    @Test
    void alternativesFromExistingEvaluatorRemainDenyByDefault() {
        var narrow = new PermissionEvaluator(Map.of(RoleCode.TENANT_ADMIN, EnumSet.of(ACCESS_MEMBERSHIP_MANAGE)));
        var evaluator = PolicyEvaluator.of(narrow);
        var selection = selection(TENANT, null, null, 1);
        var assignments = List.of(assignment(RoleCode.TENANT_ADMIN, null, null, 1));

        assertNotEquals(evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE), PolicyDecision.permitted(1));
        assertEquals(
                PolicyDecision.denied(1, PolicyReason.PERMISSION_DENIED),
                evaluator.decide(selection, assignments, TENANCY_SETTINGS_MANAGE));
    }
}
