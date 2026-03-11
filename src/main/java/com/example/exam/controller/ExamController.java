package com.example.exam.controller;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.exam.model.Exam;
import com.example.exam.model.ExamAnswer;
import com.example.exam.model.ExamAttempt;
import com.example.exam.model.ExamResult;
import com.example.exam.model.Question;
import com.example.exam.model.User;
import com.example.exam.repository.ExamAnswerRepository;
import com.example.exam.repository.ExamAttemptRepository;
import com.example.exam.repository.ExamRepository;
import com.example.exam.repository.ExamResultRepository;
import com.example.exam.repository.QuestionRepository;
import com.example.exam.repository.UserRepository;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/exam")
public class ExamController {

    @Autowired
    private ExamAttemptRepository examAttemptRepository;

    @Autowired
    private ExamRepository examRepository;

    @Autowired
    private ExamResultRepository examResultRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private ExamAnswerRepository examAnswerRepository;

    // ================= REDIRECT FOR FRIENDLY URL ===================
    @GetMapping("/{examId}")
    public String redirectToStart(@PathVariable Long examId) {
        // This allows /exam/2 to work in browser
        return "redirect:/exam/start/" + examId;
    }

    // ================= START EXAM ===================
    @GetMapping("/start/{examId}")
    public String startExam(@PathVariable Long examId, HttpSession session) {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User student = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Student not found"));

        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid exam Id"));

        // Check if exam already in progress
        ExamAttempt existingAttempt = examAttemptRepository
                .findByStudentAndExamAndStatus(student, exam, "IN_PROGRESS");

        if (existingAttempt != null) {
            session.setAttribute("attemptId", existingAttempt.getId());
            return "redirect:/exam/resume";
        }

        // Create new exam attempt
        ExamAttempt attempt = new ExamAttempt();
        attempt.setStudent(student);
        attempt.setExam(exam);
        attempt.setStartTime(LocalDateTime.now());
        attempt.setEndTime(LocalDateTime.now().plusMinutes(exam.getDurationInMinutes()));
        attempt.setStatus("IN_PROGRESS");
        examAttemptRepository.save(attempt);

     // Fetch random 60 questions from DB
        List<Question> questions = questionRepository.findRandomQuestionsByExamId(examId);

        session.setAttribute("attemptId", attempt.getId());
        session.setAttribute("examQuestions", questions);

        session.setAttribute("attemptId", attempt.getId());
        session.setAttribute("examQuestions", questions);

        return "redirect:/exam/resume";
    }

    // ================= RESUME EXAM ===================
    @GetMapping("/resume")
    public String resumeExam(Model model, HttpSession session) {

        Long attemptId = (Long) session.getAttribute("attemptId");
        if (attemptId == null) {
            return "redirect:/student/dashboard";
        }

        ExamAttempt attempt = examAttemptRepository.findById(attemptId)
                .orElseThrow(() -> new RuntimeException("Attempt not found"));

        // Get the student
        User student = attempt.getStudent();

        // Calculate remaining time in seconds
        long remainingSeconds = Duration.between(LocalDateTime.now(), attempt.getEndTime()).getSeconds();

        if (remainingSeconds <= 0) {
            attempt.setStatus("COMPLETED");
            examAttemptRepository.save(attempt);
            return "redirect:/exam/submit";
        }

        @SuppressWarnings("unchecked")
        List<Question> questions = (List<Question>) session.getAttribute("examQuestions");
        if (questions == null) {
            questions = questionRepository.findRandomQuestionsByExamId(attempt.getExam().getId());
            session.setAttribute("examQuestions", questions);
        }
        

        model.addAttribute("questions", questions);
        model.addAttribute("exam", attempt.getExam());
        model.addAttribute("remainingSeconds", remainingSeconds);
        model.addAttribute("student", student); // ✅ Add this line

        return "student/exam_page";
    }
 // ================= SUBMIT EXAM ===================
    @PostMapping("/submit")
    public String submitExam(@RequestParam Long examId,
                             @RequestParam Map<String, String> submittedAnswers,
                             HttpSession session,
                             RedirectAttributes redirectAttributes) {

        // Get logged-in user
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User student = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Get exam
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid exam Id: " + examId));

        // Get the SAME 60 random questions from session
        @SuppressWarnings("unchecked")
        List<Question> questions = (List<Question>) session.getAttribute("examQuestions");

        if (questions == null || questions.isEmpty()) {
            throw new RuntimeException("Session expired or questions not found");
        }

        int totalMarks = 0;
        int scoreAchieved = 0;

        // Create result object
        ExamResult result = new ExamResult();
        result.setStudent(student);
        result.setExam(exam);
        result.setSubmissionTime(LocalDateTime.now());

        // Save result first (so we get result ID)
        examResultRepository.save(result);

        // Loop only through selected 60 questions
        for (Question question : questions) {

            totalMarks += question.getMarks();

            String answerKey = "q_" + question.getId();
            int selectedOption = 0;

            if (submittedAnswers.containsKey(answerKey)) {
                try {
                    selectedOption = Integer.parseInt(submittedAnswers.get(answerKey));
                } catch (NumberFormatException e) {
                    selectedOption = 0;
                }

                if (selectedOption == question.getCorrectAnswer()) {
                    scoreAchieved += question.getMarks();
                }
            }

            // Save each answer
            ExamAnswer examAnswer = new ExamAnswer(result, question, selectedOption);
            examAnswerRepository.save(examAnswer);
            result.addAnswer(examAnswer);
        }

        // Update result with final score
        result.setScoreAchieved(scoreAchieved);
        result.setTotalMarks(totalMarks);
        examResultRepository.save(result);

        // Clear session (important)
        session.removeAttribute("examQuestions");
        session.removeAttribute("attemptId");

        // Pass data to result page
        redirectAttributes.addFlashAttribute("score", scoreAchieved);
        redirectAttributes.addFlashAttribute("total", totalMarks);
        redirectAttributes.addFlashAttribute("resultId", result.getId());

        return "redirect:/student/result";
    }
}
