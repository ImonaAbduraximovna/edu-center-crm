package uz.imona.educenter.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "teacher")
public class Teacher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String phone;

    /** Share of collected tuition paid to the teacher, in percent. */
    @Column(name = "share_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal sharePercent;

    @Column(nullable = false)
    private boolean active = true;

    protected Teacher() {
    }

    public Teacher(String fullName, String phone, BigDecimal sharePercent) {
        this.fullName = fullName;
        this.phone = phone;
        this.sharePercent = sharePercent;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public BigDecimal getSharePercent() {
        return sharePercent;
    }

    public boolean isActive() {
        return active;
    }
}
