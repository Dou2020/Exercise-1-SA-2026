package gt.edu.cunoc.academic.enrollments.features.liststudentcourses.web;

import gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application.ListStudentCoursesQuery;
import gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application.StudentCourseResult;

final class ListStudentCoursesWebMapper {

    private ListStudentCoursesWebMapper() {
    }

    static ListStudentCoursesQuery toQuery(long studentId) {
        return new ListStudentCoursesQuery(studentId);
    }

    static StudentCourseResponse toResponse(StudentCourseResult result) {
        return new StudentCourseResponse(result.courseId(), result.code(), result.name(), result.assignedAt());
    }
}
