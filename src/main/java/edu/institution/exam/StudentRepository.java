package edu.institution.exam;
import java.util.concurrent.ConcurrentHashMap;
public class StudentRepository {
 private final ConcurrentHashMap<String,Student> data=new ConcurrentHashMap<>();
 public boolean register(Student s){ return data.putIfAbsent(s.id(),s)==null; }
 public boolean exists(String id){return data.containsKey(id);}
 public int count(){return data.size();}
}