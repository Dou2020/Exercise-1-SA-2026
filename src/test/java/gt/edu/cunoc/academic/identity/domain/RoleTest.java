package gt.edu.cunoc.academic.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoleTest {

    @Test
    void theCoordinatorHasEveryPermission() {
        assertThat(Role.COORDINATOR.permissions()).containsExactlyInAnyOrder(Permission.values());
    }

    @Test
    void theAssistantCannotWriteCourses() {
        assertThat(Role.ASSISTANT.grants(Permission.COURSES_WRITE)).isFalse();
        assertThat(Role.ASSISTANT.permissions())
                .containsExactlyInAnyOrder(Permission.STUDENTS_WRITE, Permission.ENROLLMENTS_WRITE);
    }

    @Test
    void permissionValuesAreTheAuthoritiesOfTheToken() {
        assertThat(Permission.COURSES_WRITE.value()).isEqualTo("courses:write");
        assertThat(Permission.STUDENTS_WRITE.value()).isEqualTo("students:write");
        assertThat(Permission.ENROLLMENTS_WRITE.value()).isEqualTo("enrollments:write");
    }
}
