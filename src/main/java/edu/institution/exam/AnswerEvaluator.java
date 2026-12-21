package edu.institution.exam;
import java.util.Map;
@FunctionalInterface public interface AnswerEvaluator {int evaluate(Map<String,String> answers,Exam exam) throws Exception;}