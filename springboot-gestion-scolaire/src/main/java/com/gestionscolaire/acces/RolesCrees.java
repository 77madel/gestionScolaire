package com.gestionscolaire.acces;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Donne à un compte, dès sa création, un rôle créé par la direction : même parcours dans une école et dans une université. */
@Service
@RequiredArgsConstructor
@Transactional
public class RolesCrees {

    private final List<ReglesAcces> regles;
    private final EtablissementRepository etablissementRepository;
    private final UtilisateurService utilisateurService;

    @Transactional(readOnly = true)
    public List<RoleCree> roles() {
        return regles().map(r -> r.rolesCrees(TenantContext.get())).orElse(List.of());
    }

    /** Rôle créé qui tient lieu de rôle à chaque compte ; les autres comptes n'y sont pas. */
    @Transactional(readOnly = true)
    public Map<UUID, RoleCree> parCompte() {
        return regles().map(r -> r.rolesPrincipaux(TenantContext.get())).orElse(Map.of());
    }

    public Utilisateur creer(Utilisateur utilisateur, UUID roleId) {
        // Avant l'envoi des identifiants : un e-mail ne se rattrape pas.
        verifier(utilisateur, roleId);
        Utilisateur cree = utilisateurService.creerAvecMotDePasseGenere(utilisateur);
        regles().ifPresent(r -> r.donnerRole(cree, roleId));
        return cree;
    }

    /** roleId null : le compte reprend les droits de son type de compte. */
    public Utilisateur modifier(UUID id, Utilisateur utilisateur, UUID roleId) {
        verifier(utilisateur, roleId);
        Utilisateur modifie = utilisateurService.update(id, utilisateur);
        regles().ifPresent(r -> r.donnerRole(modifie, roleId));
        return modifie;
    }

    private void verifier(Utilisateur utilisateur, UUID roleId) {
        if (roleId != null && roles().stream().noneMatch(r -> r.id().equals(roleId) && r.base() == utilisateur.getRole())) {
            throw new RegleGestionException("Ce rôle n'existe plus ou a changé : rechargez la page et choisissez-en un autre.");
        }
    }

    private Optional<ReglesAcces> regles() {
        return Optional.ofNullable(TenantContext.get()).flatMap(etablissementRepository::findById).flatMap(e -> regles.stream().filter(r -> r.concerne(e)).findFirst());
    }
}
