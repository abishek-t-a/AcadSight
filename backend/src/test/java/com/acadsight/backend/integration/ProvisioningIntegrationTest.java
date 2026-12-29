package com.acadsight.backend.integration;

import com.acadsight.backend.dto.CreateSchoolRequest;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.service.AdminService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProvisioningIntegrationTest extends HttpTestBase {

    @Autowired AdminService adminService;

    private CreateSchoolRequest schoolRequest(String name) {
        CreateSchoolRequest r = new CreateSchoolRequest();
        r.setName(name);
        r.setAddress("Madurai");
        return r;
    }

    @Test
    void bootstrapCreatesASchoolWithAnAdminWhoMustChangePassword() {
        Long schoolId = bootstrapService.createSchool(schoolRequest("New School"), adminRequest("head@new.test"));

        assertThat(adminService.getAdmins(schoolId)).singleElement()
                .satisfies(admin -> assertThat(admin.mustChangePassword()).isTrue());
        assertThatThrownBy(() -> bootstrapService.addFirstAdmin(schoolId, adminRequest("second@new.test")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void failedBootstrapLeavesNothingBehind() {
        var admin = adminRequest("head@new.test");
        admin.setPassword(null);

        assertThatThrownBy(() -> bootstrapService.createSchool(schoolRequest("Half"), admin))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(count("schools")).isZero();
    }

    @Test
    void theLastActiveAdministratorCannotBeRemoved() {
        Long s = school("ABC");
        admin(s, "only@abc.test");
        Long adminId = adminService.getAdmins(s).get(0).userId();

        assertThatThrownBy(() -> adminService.setActive(s, adminId, false))
                .isInstanceOf(InvalidRequestException.class);

        adminService.createAdmin(s, adminRequest("second@abc.test"));
        adminService.setActive(s, adminId, false);
        assertThat(jdbc.queryForObject("select active from users where id = ?", Boolean.class, adminId)).isFalse();
    }

    @Test
    void studentsCannotHoldStaffRolesEvenThroughSql() {
        Long s = school("ABC");
        student(s, "kid@abc.test", "A1");

        assertThatThrownBy(() -> jdbc.update("insert into user_roles (user_id, role_id) "
                + "select u.id, r.id from users u, roles r where u.email = 'kid@abc.test' and r.name = 'ADMIN'"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void teacherCanBeGrantedAndLoseAdminAccess() {
        Long s = school("ABC");
        admin(s, "head@abc.test");
        Long teacherId = teacher(s, "t@abc.test");
        activate("t@abc.test");
        ApiClient head = signedIn("head@abc.test");
        ApiClient teacher = signedIn("t@abc.test");
        String base = "/api/schools/" + s;
        assertStatus(teacher.get(base + "/students"), 403);

        assertStatus(head.put(base + "/teachers/" + teacherId + "/admin-role", null), 204);
        assertStatus(teacher.get(base + "/students"), 200);

        assertStatus(head.delete(base + "/teachers/" + teacherId + "/admin-role"), 204);
        assertStatus(teacher.get(base + "/students"), 401);
    }

    @Test
    void adminPasswordResetEndsSessionsAndForcesAChange() {
        Long s = school("ABC");
        admin(s, "head@abc.test");
        Long teacherId = teacher(s, "t@abc.test");
        activate("t@abc.test");
        ApiClient teacher = signedIn("t@abc.test");

        assertStatus(signedIn("head@abc.test").post("/api/schools/" + s + "/teachers/" + teacherId + "/password",
                "{\"temporaryPassword\":\"temporary-pass\"}"), 204);

        assertStatus(teacher.get("/api/auth/me"), 401);
        assertStatus(signedIn("t@abc.test", "temporary-pass").get("/api/schools/" + s), 403);
    }
}
