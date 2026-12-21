package edu.institution.exam;
import java.time.Instant; import java.util.Map;
public record Submission(String id,String examId,String studentId,Map<String,String> answers,Instant submittedAt) {
 public Submission {if(id==null||id.isBlank()||examId==null||studentId==null||answers==null||submittedAt==null)throw new IllegalArgumentException("Incomplete submission");answers=Map.copyOf(answers);}
}