package edu.institution.exam;
import java.util.*; import java.util.concurrent.ConcurrentHashMap;
public class ResultRepository {
 private final Map<String,ExamResult> results=new ConcurrentHashMap<>();
 public void save(ExamResult r){if(results.putIfAbsent(r.submissionId(),r)!=null)throw new IllegalStateException("Duplicate result");}
 public Optional<ExamResult> find(String id){return Optional.ofNullable(results.get(id));}
}