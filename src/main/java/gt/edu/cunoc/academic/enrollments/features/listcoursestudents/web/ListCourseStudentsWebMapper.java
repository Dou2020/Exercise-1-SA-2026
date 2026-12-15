package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.web;

import java.time.LocalDate;

import gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application.CourseStudentResult;
import gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application.ListCourseStudentsQuery;

final class ListCourseStudentsWebMapper {

    private ListCourseStudentsWebMapper() {
    }

    static ListCourseStudentsQuery toQuery(String code, LocalDate from, LocalDate to) {
        return new ListCourseStudentsQuery(code, from, to);
    }

    static CourseStudentResponse toResponse(CourseStudentResult result) {
        return new CourseStudentResponse(result.studentId(), result.carne(), result.name(), result.email(),
                result.assignedAt());
    }
}
