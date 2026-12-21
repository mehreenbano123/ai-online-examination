package edu.institution.exam;
import java.time.Instant;
public record ExamResult(String submissionId,String examId,String studentId,int marks,int maxMarks,Instant evaluatedAt) {
 public ExamResult {if(marks<0||maxMarks<=0||marks>maxMarks)throw new IllegalArgumentException("Invalid marks");}
 public double percentage(){return marks*100.0/maxMarks;}
}