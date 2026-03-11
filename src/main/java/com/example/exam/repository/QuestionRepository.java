package com.example.exam.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.exam.model.Question;

public interface QuestionRepository extends JpaRepository<Question, Long> {

	 @Query(value = "SELECT * FROM question WHERE exam_id = :examId ORDER BY RAND() LIMIT 60", nativeQuery = true)
	    List<Question> findRandomQuestionsByExamId(@Param("examId") Long examId);
}
