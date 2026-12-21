package edu.institution.exam;
public record Student(String id, String name, String email) {
 public Student { if(id==null||id.isBlank()||name==null||name.isBlank()||email==null||!email.contains("@")) throw new IllegalArgumentException("Invalid student details"); }
}