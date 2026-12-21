package edu.institution.exam;
import java.time.Instant;
public record Exam(String id,String title,Instant opensAt,Instant deadline,int maxMarks) {
 public Exam {if(id==null||id.isBlank()||title==null||title.isBlank()||opensAt==null||deadline==null||!deadline.isAfter(opensAt)||maxMarks<=0)throw new IllegalArgumentException("Invalid exam");}
 public boolean accepts(Instant t){return !t.isBefore(opensAt)&&!t.isAfter(deadline);}
}