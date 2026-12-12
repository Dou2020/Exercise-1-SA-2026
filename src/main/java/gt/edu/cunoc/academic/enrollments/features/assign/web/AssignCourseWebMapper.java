package gt.edu.cunoc.academic.enrollments.features.assign.web;

import gt.edu.cunoc.academic.enrollments.features.assign.application.AssignCourseCommand;
import gt.edu.cunoc.academic.enrollments.features.assign.application.AssignCourseResult;

final class AssignCourseWebMapper {

    private AssignCourseWebMapper() {
    }

    static AssignCourseCommand toCommand(long studentId, AssignCourseRequest request) {
        return new AssignCourseCommand(studentId, request.courseId());
    }

    static AssignCourseResponse toResponse(AssignCourseResult result) {
        return new AssignCourseResponse(result.studentId(), result.courseId(), result.courseCode(),
                result.courseName(), result.assignedAt());
    }
}
