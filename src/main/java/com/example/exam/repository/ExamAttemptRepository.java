package com.example.exam.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.exam.model.ExamAttempt;
import com.example.exam.model.User;
import com.example.exam.model.Exam;

public interface ExamAttemptRepository
        extends JpaRepository<ExamAttempt, Long> {

    ExamAttempt findByStudentAndExamAndStatus(
            User student, Exam exam, String status);
}
