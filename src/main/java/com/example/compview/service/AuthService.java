package com.example.compview.service;

import com.example.compview.model.AppUser;
import com.example.compview.model.Room;
import com.example.compview.model.UserRole;
import com.example.compview.util.AppException;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Labels;
import com.example.compview.util.PasswordHasher;
import com.example.compview.util.Queries;

import java.util.List;
import java.util.Locale;

/**
 * Authentication & session context.
 *
 * <p>Ο έλεγχος γίνεται αποκλειστικά με HQL πάνω στο {@link AppUser}: αναζήτηση με
 * {@code lower(u.username) = :username}, επαλήθευση hash και έλεγχος ρόλου
 * ({@code PROFESSOR}, {@code LAB_MANAGER}, {@code ADMIN}).</p>
 */
public class AuthService {

    private final RoomService roomService = new RoomService();

    /**
     * Συνδέει τον χρήστη και ενημερώνει το {@link SessionContext}.
     *
     * <p>Αν το {@code password_hash} είναι ακόμη placeholder των seed δεδομένων, το
     * πρώτο επιτυχές login το αντικαθιστά με {@code {sha256}} hash του κωδικού που
     * δόθηκε (ενεργοποίηση λογαριασμού), ώστε η εφαρμογή να είναι usable χωρίς
     * χειροκίνητη SQL. Αν υπάρχει πραγματικό bcrypt/SHA-256 hash, γίνεται κανονική
     * επαλήθευση.</p>
     *
     * @param expectedRole ο ρόλος που επέλεξε ο χρήστης στο SignIn (ή {@code null})
     */
    public AppUser login(String username, String password, UserRole expectedRole) {
        if (username == null || username.isBlank()) {
            throw new AppException("Συμπληρώστε το όνομα χρήστη.");
        }
        if (password == null || password.isEmpty()) {
            throw new AppException("Συμπληρώστε τον κωδικό πρόσβασης.");
        }

        String normalizedUsername = username.strip().toLowerCase(Locale.ROOT);

        AppUser user = HibernateUtil.write(session -> {
            List<AppUser> users = session.createQuery(
                            "select u from AppUser u left join fetch u.department "
                                    + "where lower(u.username) = :username",
                            AppUser.class)
                    .setParameter("username", normalizedUsername)
                    .setMaxResults(1)
                    .getResultList();
            if (users.isEmpty()) {
                throw new AppException("Λανθασμένο όνομα χρήστη ή κωδικός πρόσβασης.");
            }
            AppUser candidate = users.get(0);

            if (PasswordHasher.isPlaceholder(candidate.getPasswordHash())) {
                if (password.length() < 4) {
                    throw new AppException("Ο κωδικός πρέπει να έχει τουλάχιστον 4 χαρακτήρες.");
                }
                candidate.setPasswordHash(PasswordHasher.hash(password));
                System.out.println("[AuthService] Ενεργοποίηση λογαριασμού '" + candidate.getUsername()
                        + "': placeholder hash → SHA-256.");
            } else if (!PasswordHasher.matches(password, candidate.getPasswordHash())) {
                throw new AppException("Λανθασμένο όνομα χρήστη ή κωδικός πρόσβασης.");
            }

            if (expectedRole != null && candidate.getRole() != expectedRole) {
                throw new AppException("Ο λογαριασμός '" + candidate.getUsername() + "' έχει ρόλο "
                        + Labels.role(candidate.getRole()) + ", όχι "
                        + Labels.role(expectedRole) + ".");
            }
            return candidate;
        });

        Room responsibleRoom = roomService.findResponsibleRoom(user.getUserId());
        SessionContext.signIn(user, responsibleRoom);
        return user;
    }

    public void logout() {
        SessionContext.signOut();
    }

    /** Όλοι οι χρήστες, για combos (π.χ. φίλτρο actor στο audit log). */
    public List<AppUser> findAll() {
        return HibernateUtil.read(session -> session.createQuery(
                        "select u from AppUser u left join fetch u.department "
                                + "order by u.lastName, u.firstName",
                        AppUser.class)
                .getResultList());
    }

    public List<AppUser> findByRole(UserRole role) {
        Hql where = new Hql("");
        where.and("u.role = :role", "role", role);
        return HibernateUtil.read(session -> Queries.list(session,
                "select u from AppUser u left join fetch u.department where 1=1",
                AppUser.class, where, "u.lastName, u.firstName"));
    }

    /** Αναζήτηση με username ή ονοματεπώνυμο (για το πεδίο «Παραλήπτης» του modal). */
    public AppUser findByUsernameOrName(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.strip().toLowerCase(Locale.ROOT);
        String like = "%" + text + "%";
        List<AppUser> users = HibernateUtil.read(session -> session.createQuery(
                        "select u from AppUser u left join fetch u.department "
                                + "where lower(u.username) = :exact "
                                + "or lower(u.username) like :like "
                                + "or lower(u.firstName) like :like "
                                + "or lower(u.lastName) like :like",
                        AppUser.class)
                .setParameter("exact", text)
                .setParameter("like", like)
                .setMaxResults(1)
                .getResultList());
        return users.isEmpty() ? null : users.get(0);
    }

    /** Προεπιλεγμένος παραλήπτης: ο πρώτος {@code ADMIN} (όπως κάνει και η seed). */
    public AppUser findDefaultRecipient() {
        Hql where = new Hql("");
        where.and("u.role = :role", "role", UserRole.ADMIN);
        return HibernateUtil.read(session -> Queries.first(session,
                "select u from AppUser u left join fetch u.department where 1=1 order by u.userId",
                AppUser.class, where));
    }

    public AppUser findById(Integer userId) {
        if (userId == null) {
            return null;
        }
        return HibernateUtil.read(session -> session.find(AppUser.class, userId));
    }
}
