package gt.edu.cunoc.academic.students.features.register.web;

import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentCommand;
import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentResult;

final class RegisterStudentWebMapper {

    private RegisterStudentWebMapper() {
    }

    static RegisterStudentCommand toCommand(RegisterStudentRequest request) {
        return new RegisterStudentCommand(request.carne(), request.name(), request.email());
    }

    static RegisterStudentResponse toResponse(RegisterStudentResult result) {
        return new RegisterStudentResponse(result.id(), result.carne(), result.name(), result.email(),
                result.registeredAt());
    }
}
