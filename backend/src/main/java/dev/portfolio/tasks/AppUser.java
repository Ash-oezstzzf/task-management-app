package dev.portfolio.tasks;
import jakarta.persistence.*; import java.time.Instant; import java.util.UUID;
@Entity @Table(name="app_users") public class AppUser {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(nullable=false,unique=true,length=254) private String email;
 @Column(nullable=false,length=100) private String passwordHash;
 @Enumerated(EnumType.STRING) @Column(name="app_role",nullable=false,length=20) private AppRole role=AppRole.USER;
 @Column(nullable=false) private Instant createdAt=Instant.now();
 protected AppUser() {}
 public AppUser(String email,String passwordHash){this.email=email.strip().toLowerCase(java.util.Locale.ROOT);this.passwordHash=passwordHash;}
 public UUID getId(){return id;} public String getEmail(){return email;} public String getPasswordHash(){return passwordHash;} public AppRole getRole(){return role;} public Instant getCreatedAt(){return createdAt;}
}
