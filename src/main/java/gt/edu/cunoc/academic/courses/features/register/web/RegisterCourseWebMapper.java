package gt.edu.cunoc.academic.courses.features.register.web;

import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseCommand;
import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseResult;

final class RegisterCourseWebMapper {

    private RegisterCourseWebMapper() {
    }

    static RegisterCourseCommand toCommand(RegisterCourseRequest request) {
        return new RegisterCourseCommand(request.code(), request.name(), request.capacity());
    }

    static RegisterCourseResponse toResponse(RegisterCourseResult result) {
        return new RegisterCourseResponse(result.id(), result.code(), result.name(), result.capacity(),
                result.availableSeats());
    }
}
