package edu.institution.exam;
import java.util.*; import java.util.concurrent.ConcurrentHashMap;
public class ExamRepository {
 private final Map<String,Exam> exams=new ConcurrentHashMap<>();
 public void add(Exam e){exams.put(e.id(),e);}
 public Optional<Exam> find(String id){return Optional.ofNullable(exams.get(id));}
}