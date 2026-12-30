package com.gestionscolaire.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.Optional;

/**
 * Règles d'accès par rôle. Politique générale :
 * - lecture (GET) : ouverte au personnel ; un élève ou un parent n'a que LECTURES_DES_FAMILLES,
 *   et seulement son dossier ou celui de son enfant (SecurityService) ;
 * - écriture (POST/PUT/DELETE) : restreinte aux rôles métier concernés par le module.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String DROIT_REGLE = SecurityConfig.class.getName() + ".droitRegle";

    private final ObjectProvider<ExtensionSecurite> extensionSecurite;
    private final CustomUserDetailsService userDetailsService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JwtAuthenticationEntryPoint authenticationEntryPoint;
    private final CustomAccessDeniedHandler accessDeniedHandler;

    @Value("${app.securite.cors-origines:*}")
    private List<String> origines;

    private static final String ADMIN = "ADMINISTRATEUR";
    private static final String SECRETARIAT = "SECRETARIAT";
    private static final String PEDAGOGIQUE = "RESPONSABLE_PEDAGOGIQUE";
    private static final String ENSEIGNANT = "ENSEIGNANT";
    private static final String BIBLIOTHECAIRE = "BIBLIOTHECAIRE";
    /** Rôle plateforme, au-dessus des établissements - cf. Role.SUPER_ADMIN / docs/MULTI_ETABLISSEMENT.md. */
    private static final String SUPER_ADMIN = "SUPER_ADMIN";

    /** Adresses du personnel que les motifs des familles couvriraient aussi. */
    private static final String[] LECTURES_DU_PERSONNEL = {"/api/eleves/doublons"};
    private static final String[] LECTURES_DES_FAMILLES = {
            "/api/annees-scolaires", "/api/annees-scolaires/*", "/api/periodes", "/api/matieres", "/api/salles", "/api/enseignants", "/api/classes/*", "/api/creneaux-edt/classe/**",
            "/api/etablissement", "/api/etablissement/*/logo", "/api/supports/*/fichier", "/api/tuteurs/moi", "/api/inscriptions/eleve/*/historique",
            "/api/eleves/*", "/api/eleves/*/photo", "/api/notes/eleve/*",
            "/api/jours-non-travailles", "/api/absences/*", "/api/absences/*/justificatif", "/api/absences/eleve/**",
            "/api/cartes-eleves/*", "/api/cartes-eleves/*/pdf", "/api/cartes-eleves/eleve/**"};

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint(authenticationEntryPoint)
                    .accessDeniedHandler(accessDeniedHandler))
            .authorizeHttpRequests(auth -> auth
                // Droits réglés par l'établissement (université ou école) : ils passent avant toutes les règles ci-dessous, qui restent celles par défaut.
                .requestMatchers(requete -> Boolean.TRUE.equals(droitRegle(requete))).authenticated()
                .requestMatchers(requete -> Boolean.FALSE.equals(droitRegle(requete))).denyAll()
                // --- Public ---
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                // Aucune donnée sensible (statut UP/DOWN, version de build) - seuls ces deux
                // endpoints sont même activés (management.endpoints.web.exposure.include,
                // application.yml) ; env/beans/metrics restent désactivés quoi qu'il arrive.
                // Volontairement ouvert sans authentification : un healthcheck Docker/une sonde
                // d'orchestrateur n'a pas de jeton - cf. docs/OBSERVABILITE.md.
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                // Lecture publique agrégée du site vitrine (futur front public, sans jeton) -
                // cf. VitrinePubliqueController. N'expose que le contenu marketing, jamais les
                // données métier (élèves, notes, paiements...).
                .requestMatchers(HttpMethod.GET, "/api/public/vitrine/**").permitAll()
                // Candidature en ligne : le candidat n'a pas de compte. Chaque dossier exige son numéro et son
                // code d'accès, contrôlés par CandidatureEnLigneService. De même pour la réinscription d'un étudiant,
                // avec son matricule (ReinscriptionEnLigneService).
                .requestMatchers("/api/public/candidatures/**", "/api/public/reinscriptions/**", "/api/public/preinscriptions/**").permitAll()
                // Lien personnel d'un bulletin : il n'ouvre rien sans le code envoyé au parent (LienBulletin).
                .requestMatchers("/api/public/bulletins/**").permitAll()
                // Contrôle d'une carte d'étudiant, d'un relevé de notes ou d'un diplôme : le QR code porte un code tiré au hasard, sans autre accès.
                // Un diplôme se vérifie aussi avec son numéro et le nom de son titulaire (VerificationDocument).
                .requestMatchers(HttpMethod.GET, "/api/public/cartes-eleves/*").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/cartes-eleves/controle/*").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers(HttpMethod.GET, "/api/public/cartes/**", "/api/public/releves/**", "/api/public/documents/**", "/api/public/recus/**", "/api/public/recus-scolarite/*", "/api/public/documents-scolaires/*").permitAll()
                // Ce que l'université fait des données personnelles : lu avant d'ouvrir un dossier.
                .requestMatchers(HttpMethod.GET, "/api/public/confidentialite/**", "/api/public/donnees-ecole/*").permitAll()
                // Appelée par Meta : la signature de chaque envoi est vérifiée.
                .requestMatchers("/api/public/whatsapp").permitAll()

                // --- Rôle plateforme SUPER_ADMIN (cf. Role.SUPER_ADMIN) : uniquement les sauvegardes
                // de la base partagée et son propre profil - jamais les données d'un établissement
                // (ce compte n'en a pas, il n'est rattaché à un établissement que par contrainte
                // technique de clé étrangère). Règle déclarée avant les catch-all GET/anyRequest
                // ci-dessous, qui excluent désormais explicitement ce rôle.
                .requestMatchers("/api/mon-compte/**").authenticated()
                // Le bibliothécaire n'est pas dans les catch-all : il lui faut ici le profil (menu) et ses notifications.
                .requestMatchers(HttpMethod.GET, "/api/etablissement/profil").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT, "PARENT", "ELEVE", BIBLIOTHECAIRE)
                .requestMatchers("/api/espace-eleve/notifications/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT, "PARENT", "ELEVE", BIBLIOTHECAIRE)
                .requestMatchers("/api/sauvegardes/**").hasRole(SUPER_ADMIN)

                // --- Établissements : SUPER_ADMIN pilote la plateforme (inscription, liste,
                // activation/désactivation, suppression) - un administrateur d'établissement ne
                // gère que la configuration du sien (vérifié en plus au niveau service, cf.
                // EtablissementServiceImpl.findById/verifierMemeEtablissementOuSuperAdmin).
                // Règles déclarées avant le catch-all POST/PUT/DELETE "/api/etablissement/**" ADMIN
                // plus bas, qui continue de couvrir le reste (logo, maquette de bulletin).
                .requestMatchers(HttpMethod.GET, "/api/etablissement/tous").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/etablissement/plateforme/*").hasRole(SUPER_ADMIN)
                // --- Annuaire minimal + transferts inter-établissements : ADMINISTRATEUR uniquement,
                // des deux côtés (origine ET destination) - cf. DemandeTransfertEleveController.
                .requestMatchers(HttpMethod.GET, "/api/etablissement/annuaire").hasRole(ADMIN)
                .requestMatchers("/api/demandes-transfert/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/etablissement/creer-avec-admin").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/etablissement/*/activer").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/etablissement/*/desactiver").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/etablissement/**").hasRole(SUPER_ADMIN)
                // Contenu du site vitrine (slogan, réseaux sociaux...) : ADMIN+SECRETARIAT, à la
                // différence de la configuration sensible ci-dessous (carte/bulletin, ADMIN/SUPER_ADMIN
                // uniquement) - règle plus spécifique, déclarée avant le catch-all PUT générique.
                // Changement de profil : contrôles dédiés (verrou dès la première inscription), plateforme uniquement.
                .requestMatchers(HttpMethod.PUT, "/api/etablissement/*/profil").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.PUT, "/api/etablissement/*/vitrine").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.PUT, "/api/etablissement/**").hasAnyRole(ADMIN, SUPER_ADMIN)

                // --- Administration & utilisateurs : réservé à l'administrateur ---
                .requestMatchers("/api/utilisateurs/**").hasRole(ADMIN)
                // --- Audit plateforme (tous établissements) : réservé au SUPER_ADMIN, déclaré avant
                // la règle ADMIN ci-dessous qui ne couvre que l'établissement courant.
                .requestMatchers(HttpMethod.GET, "/api/journal-audit/plateforme").hasRole(SUPER_ADMIN)
                .requestMatchers("/api/journal-audit/**").hasRole(ADMIN)
                // --- Statistiques plateforme (tous établissements) : réservé au SUPER_ADMIN, déclaré
                // avant le catch-all GET générique plus bas qui l'exclut explicitement. ---
                .requestMatchers(HttpMethod.GET, "/api/statistiques/plateforme", "/api/statistiques/plateforme/**").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/etablissement/**").hasRole(ADMIN)

                // --- Années scolaires : changer l'année active impacte tout l'établissement ---
                .requestMatchers(HttpMethod.POST, "/api/annees-scolaires/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PUT, "/api/annees-scolaires/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/annees-scolaires/**").hasRole(ADMIN)

                // --- Périodes : la date limite de saisie des notes ne doit être modifiable que par la
                // direction - cf. NOT-05 (la modifier équivaut à déverrouiller la saisie pour toute l'école).
                .requestMatchers(HttpMethod.POST, "/api/periodes/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.PUT, "/api/periodes/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.DELETE, "/api/periodes/**").hasAnyRole(ADMIN, PEDAGOGIQUE)

                // --- Inscription & scolarité : administration + secrétariat ---
                // Un paiement ne s'efface pas : son annulation se demande, puis la direction l'accepte ou la refuse.
                .requestMatchers(HttpMethod.POST, "/api/paiements-scolarite/*/annulation/*").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/paiements-scolarite/*/remboursement", "/api/remises-scolarite/*/*", "/api/caisses/sans-internet/*/annuler").hasRole(ADMIN)
                .requestMatchers("/api/paiements-scolarite/echeancier/*").hasRole(ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/paiements-scolarite/**").denyAll()
                .requestMatchers("/api/tarifs-scolarite/**", "/api/remises-scolarite/**", "/api/caisses/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.POST, "/api/eleves/**", "/api/tuteurs/**", "/api/inscriptions/**",
                        "/api/cartes-eleves/**", "/api/paiements-scolarite/**", "/api/sorties-eleves/**",
                        "/api/pieces-justificatives/**", "/api/vitrine/**")
                        .hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.PUT, "/api/eleves/**", "/api/tuteurs/**", "/api/inscriptions/**",
                        "/api/paiements-scolarite/**", "/api/vitrine/**")
                        .hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.DELETE, "/api/eleves/**", "/api/tuteurs/**", "/api/inscriptions/**",
                        "/api/paiements-scolarite/**", "/api/pieces-justificatives/**", "/api/vitrine/**")
                        .hasAnyRole(ADMIN, SECRETARIAT)
                // --- Corbeille (soft-delete) : même niveau de sensibilité que la suppression elle-même -
                // cf. plan "Soft-delete". Règle déclarée avant le catch-all GET générique plus bas.
                .requestMatchers(HttpMethod.GET, "/api/eleves/supprimes")
                        .hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.POST, "/api/decisions-fin-annee/*/rouvrir").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PUT, "/api/decisions-fin-annee/reglages").hasRole(ADMIN)
                .requestMatchers("/api/decisions-fin-annee/**", "/api/orientation/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers("/api/annees-scolaires/*/rentree").hasRole(ADMIN)
                .requestMatchers("/api/anciens-eleves", "/api/anciens-eleves/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/mes-examens", "/api/mes-examens/**", "/api/mon-cahier", "/api/mon-cahier/**", "/api/mon-dossier", "/api/mon-dossier/**").hasRole(ENSEIGNANT)
                // Examens nationaux (DEF, BAC) : saisie des résultats qui conditionnent les décisions de fin d'année.
                .requestMatchers("/api/examens", "/api/examens/**").hasAnyRole(ADMIN, PEDAGOGIQUE)

                // --- Classes, niveaux, filières, matières, salles, emploi du temps : administration + pédagogie ---
                .requestMatchers(HttpMethod.POST, "/api/classes/**", "/api/niveaux/**", "/api/filieres/**", "/api/matieres/**",
                        "/api/matiere-niveau/**", "/api/parametrage-evaluation/**", "/api/affectations-enseignants/**",
                        "/api/salles/**", "/api/enseignants/**")
                        .hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.PUT, "/api/classes/**", "/api/niveaux/**", "/api/filieres/**", "/api/matieres/**",
                        "/api/matiere-niveau/**", "/api/parametrage-evaluation/**", "/api/salles/**",
                        "/api/enseignants/**")
                        .hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.DELETE, "/api/classes/**", "/api/niveaux/**", "/api/filieres/**", "/api/matieres/**",
                        "/api/matiere-niveau/**", "/api/parametrage-evaluation/**", "/api/affectations-enseignants/**",
                        "/api/salles/**", "/api/enseignants/**")
                        .hasAnyRole(ADMIN, PEDAGOGIQUE)

                .requestMatchers("/api/emplois-du-temps/**", "/api/grilles-horaires/**", "/api/disponibilites/**", "/api/remplacements/**", "/api/repartition-classes").hasAnyRole(ADMIN, PEDAGOGIQUE)

                // Documents administratifs : la direction, et le personnel à qui elle en donne le droit.
                .requestMatchers("/api/documents-scolaires/**").hasRole(ADMIN)

                // --- Absences : administration, secrétariat, enseignants (appel) ---
                // L'enseignant signale une absence ; seule la surveillance la justifie.
                .requestMatchers(HttpMethod.POST, "/api/absences/*/*").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers("/api/appels/**").hasAnyRole(ADMIN, SECRETARIAT, ENSEIGNANT)
                .requestMatchers("/api/suivi-absences/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/absences/**").hasAnyRole(ADMIN, SECRETARIAT, ENSEIGNANT)
                .requestMatchers(HttpMethod.PUT, "/api/absences/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.DELETE, "/api/absences/**").hasAnyRole(ADMIN, SECRETARIAT)

                // --- Lettres d'avertissement (absences répétées) : administration, secrétariat ---
                .requestMatchers(HttpMethod.POST, "/api/lettres-avertissement/**").hasAnyRole(ADMIN, SECRETARIAT)

                // --- Incidents disciplinaires : administration, secrétariat, enseignants, pédagogie ---
                // L'enseignant signale un fait et suit ceux qu'il a signalés ; la suite revient à la surveillance, et les mesures les plus lourdes à la direction.
                .requestMatchers("/api/incidents-discipline/sanctions/*/repondre", "/api/reglage-vie-scolaire").hasRole(ADMIN)
                .requestMatchers("/api/incidents-discipline").hasAnyRole(ADMIN, SECRETARIAT, ENSEIGNANT, PEDAGOGIQUE)
                .requestMatchers("/api/incidents-discipline/conseil", "/api/incidents-discipline/conseil/**", "/api/cahier-de-textes", "/api/cahier-de-textes/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers("/api/billets", "/api/billets/**", "/api/entrees", "/api/entrees/*", "/api/manuels", "/api/manuels/**").hasRole(ADMIN)
                .requestMatchers("/api/donnees-ecole/**", "/api/automatismes", "/api/automatismes/*").hasRole(ADMIN)
                // L'enseignant voit les résultats de ses classes ; la synthèse, avec l'argent reçu, et l'envoi des états sont à la direction.
                .requestMatchers("/api/pilotage/synthese", "/api/pilotage/reglages").hasRole(ADMIN)
                .requestMatchers("/api/pilotage/resultats", "/api/pilotage/resultats/**").hasAnyRole(ADMIN, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers(HttpMethod.GET, "/api/pilotage/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers("/api/pilotage/**").hasRole(ADMIN)
                .requestMatchers("/api/personnel/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                // Tous les comptes peuvent signaler ; seule la personne désignée lit (Signalements).
                .requestMatchers("/api/signalements", "/api/signalements/*").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT, "ELEVE", "PARENT")
                .requestMatchers(HttpMethod.POST, "/api/incidents-discipline/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.DELETE, "/api/incidents-discipline/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)

                // --- Notes & bulletins : administration + enseignants ---
                // Dérogation exceptionnelle de date limite de saisie : réservée à la direction, jamais à
                // l'enseignant lui-même - cf. NOT-05. Règle plus spécifique, déclarée avant la règle générale
                // ci-dessous (Spring Security retient la première règle qui correspond à la requête).
                .requestMatchers(HttpMethod.POST, "/api/evaluations/*/deroger").hasAnyRole(ADMIN, PEDAGOGIQUE)
                // L'enseignant écrit ses appréciations, le professeur principal calcule ; seule la direction publie, corrige, retire et voit qui n'a pas payé.
                .requestMatchers(HttpMethod.POST, "/api/bulletins/publier", "/api/bulletins/*/nouvelle-version", "/api/bulletins/*/liberer").hasRole(ADMIN)
                .requestMatchers("/api/bulletins/envois", "/api/bulletins/envois/**", "/api/bulletins/retenus").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PUT, "/api/bulletins/reglages").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/bulletins/controler", "/api/bulletins/calculer-niveau").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.DELETE, "/api/bulletins/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/evaluations/**", "/api/notes/**", "/api/bulletins/**",
                        "/api/cours/**", "/api/chapitres/**", "/api/supports/**")
                        .hasAnyRole(ADMIN, ENSEIGNANT)
                .requestMatchers(HttpMethod.PUT, "/api/evaluations/**", "/api/notes/**", "/api/bulletins/**",
                        "/api/cours/**", "/api/chapitres/**", "/api/supports/**")
                        .hasAnyRole(ADMIN, ENSEIGNANT)
                .requestMatchers(HttpMethod.DELETE, "/api/evaluations/**", "/api/notes/**", "/api/bulletins/**",
                        "/api/cours/**", "/api/chapitres/**", "/api/supports/**")
                        .hasAnyRole(ADMIN, ENSEIGNANT)
                // --- Corbeille (soft-delete) : même niveau de sensibilité que la suppression elle-même. ---
                .requestMatchers(HttpMethod.GET, "/api/notes/supprimes")
                        .hasAnyRole(ADMIN, ENSEIGNANT)

                // --- Communication : administration + secrétariat + direction pédagogique déclenchent les envois ---
                .requestMatchers("/api/messages-ecole/**", "/api/rendez-vous/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/reglage-messages/**").hasRole(ADMIN)

                // --- Espace université (404 hors profil Université, cf. ModuleRequis) : personnel uniquement.
                // La direction valide les maquettes, le responsable pédagogique les compose, la scolarité
                // tient la structure (facultés, départements, formations).
                // Candidatures, inscriptions et frais : fermés aux enseignants ; l'ouverture d'une année, les frais,
                // les dérogations et les annulations reviennent à la direction.
                // Emploi du temps : l'étudiant et l'enseignant lisent le leur ; l'enseignant déclare ses séances faites.
                .requestMatchers(HttpMethod.GET, "/api/universite/mon-planning/**").hasAnyRole(ENSEIGNANT, "ELEVE")
                .requestMatchers(HttpMethod.POST, "/api/universite/planning/seances/*/faite")
                        .hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/universite/planning/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                // Appel : l'enseignant fait celui de ses séances ; l'étudiant voit ses absences et dépose ses justificatifs,
                // que la scolarité accepte ou refuse.
                .requestMatchers("/api/universite/mes-absences/**").hasRole("ELEVE")
                .requestMatchers(HttpMethod.GET, "/api/universite/presences/seances/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers(HttpMethod.PUT, "/api/universite/presences/seances/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers(HttpMethod.PUT, "/api/universite/presences/reglage").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/presences/justificatifs/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers("/api/universite/presences/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                // Notes : l'enseignant crée les épreuves et saisit les notes de ses cours, le responsable et la direction les
                // verrouillent et décident des corrections ; l'étudiant ne voit que ses dates.
                .requestMatchers("/api/universite/mes-epreuves/**").hasRole("ELEVE")
                // Jurys : le responsable et la direction les constituent ; la délibération n'est ouverte qu'aux membres, ce que
                // contrôle JuryService. Les étudiants voient leurs résultats une fois publiés.
                .requestMatchers("/api/universite/mes-resultats").hasRole("ELEVE")
                .requestMatchers(HttpMethod.PUT, "/api/universite/jurys").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.GET, "/api/universite/jurys").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.POST, "/api/universite/jurys/*/publier").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.POST, "/api/universite/jurys/*/rouvrir").hasRole(ADMIN)
                .requestMatchers("/api/universite/jurys/**", "/api/universite/proces-verbaux/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/universite/releves").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                // Diplômes : la direction fixe les règles et les modèles, et annule ; elle reconnaît avec le responsable les semestres
                // acquis ailleurs ; la scolarité édite et remet.
                .requestMatchers("/api/universite/mes-documents").hasRole("ELEVE")
                .requestMatchers(HttpMethod.GET, "/api/universite/diplomes/modeles/signatures/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/universite/diplomes/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.PUT, "/api/universite/diplomes/reglage", "/api/universite/diplomes/modeles").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/diplomes/modeles/apercu", "/api/universite/diplomes/modeles/fonds", "/api/universite/diplomes/modeles/signatures", "/api/universite/diplomes/documents/*/annuler").hasRole(ADMIN)
                .requestMatchers("/api/universite/diplomes/semestres-reconnus/**", "/api/universite/diplomes/formations/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers("/api/universite/diplomes/**").hasAnyRole(ADMIN, SECRETARIAT)
                // Examens : la scolarité, le responsable et la direction les organisent ; le surveillant a sa feuille d'émargement.
                .requestMatchers("/api/universite/mes-surveillances").hasRole(ENSEIGNANT)
                .requestMatchers(HttpMethod.GET, "/api/universite/examens/*/emargement").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/universite/examens/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                // Demandes : chaque service répond à son tour, ce que contrôle DemandeService ; la direction règle délais et circuits.
                .requestMatchers("/api/universite/mes-demandes/**").hasRole("ELEVE")
                .requestMatchers(HttpMethod.PUT, "/api/universite/demandes/reglage").hasRole(ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/universite/demandes/reglage").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/demandes/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                // Bibliothèque : catalogue pour tous, guichet pour le bibliothécaire, ou la scolarité là où il n'y en a pas. Un document confidentiel ne se télécharge pas, ce que contrôle CatalogueService.
                .requestMatchers("/api/universite/bibliotheque/catalogue/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT, "ELEVE", BIBLIOTHECAIRE)
                .requestMatchers("/api/universite/bibliotheque/moi/**").hasAnyRole(ENSEIGNANT, "ELEVE")
                .requestMatchers(HttpMethod.PUT, "/api/universite/bibliotheque/reglage").hasAnyRole(ADMIN, BIBLIOTHECAIRE)
                .requestMatchers("/api/universite/bibliotheque/**").hasAnyRole(ADMIN, SECRETARIAT, BIBLIOTHECAIRE)
                // Cours : l'enseignant les tient, le responsable et la direction les lisent. EspaceCours limite chacun, étudiant compris, à ses cours.
                .requestMatchers("/api/universite/mes-cours/**").hasRole("ELEVE")
                .requestMatchers("/api/universite/mon-accueil").hasRole(ENSEIGNANT)
                .requestMatchers("/api/universite/mes-avis/**").hasRole("ELEVE")
                .requestMatchers("/api/universite/avis-recus").hasRole(ENSEIGNANT)
                .requestMatchers(HttpMethod.PUT, "/api/universite/enquetes/reglage").hasRole(ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/universite/enquetes/commentaires/*").hasRole(ADMIN)
                .requestMatchers("/api/universite/enquetes/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                // Garants : la scolarité tient les comptes, l'étudiant autorise, et le garant n'a que ce qui suit (cf. SecuriteConnexion.autorise).
                .requestMatchers("/api/universite/garant/**").hasRole("PARENT")
                .requestMatchers("/api/universite/mes-garants/**").hasRole("ELEVE")
                .requestMatchers("/api/universite/reglage-garants").hasRole(ADMIN)
                .requestMatchers("/api/universite/garants/**").hasAnyRole(ADMIN, SECRETARIAT)
                // Annonces et messages (EF-POR-04 à 08) : les modèles et la limite de SMS sont à la direction.
                // Dossier de l'étudiant : sanctions, fusions et archivage à la direction, sauf droit donné.
                .requestMatchers("/api/universite/sanctions/**", "/api/universite/archives/**", "/api/universite/reglage-dossiers").hasRole(ADMIN)
                .requestMatchers("/api/universite/doublons/*/**").hasRole(ADMIN)
                .requestMatchers("/api/universite/doublons").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.GET, "/api/universite/dossiers", "/api/universite/dossiers/*", "/api/universite/dossiers/*/resultats", "/api/universite/dossiers/*/documents")
                        .hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/dossiers/**", "/api/universite/pieces-etudiant/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers("/api/universite/messagerie/**").hasRole(ADMIN)
                .requestMatchers("/api/universite/messages/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers("/api/universite/annonces/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                // Sécurité : comptes, sessions et journal ne sont ouverts qu'à la direction.
                .requestMatchers("/api/universite/securite/**", "/api/securite/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/droits/moi", "/api/ma-journee").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/droits/**").hasRole(ADMIN)
                // Statistiques : StatistiqueService réserve en plus les finances à la direction et à la scolarité.
                .requestMatchers(HttpMethod.PUT, "/api/universite/statistiques/reglage").hasRole(ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/universite/statistiques/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/statistiques/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers("/api/universite/mes-heures/**").hasRole(ENSEIGNANT)
                .requestMatchers(HttpMethod.PUT, "/api/universite/vacations/reglage").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/vacations/taux", "/api/universite/vacations/heures/approuver", "/api/universite/vacations/etats/*/annuler").hasRole(ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/universite/vacations/taux/*").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/vacations/heures/valider", "/api/universite/vacations/heures/renvoyer").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.GET, "/api/universite/vacations/enseignants/**", "/api/universite/vacations/heures").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/vacations/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.PUT, "/api/universite/cours/reglage").hasRole(ADMIN)
                .requestMatchers("/api/universite/cours/miens").hasRole(ENSEIGNANT)
                .requestMatchers(HttpMethod.GET, "/api/universite/cours/**").hasAnyRole(ADMIN, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/universite/cours/**").hasRole(ENSEIGNANT)
                // Stages et mémoires : un enseignant n'atteint que ceux qu'il dirige ou juge, ce que contrôle VueMemoire. Le président du jury note.
                .requestMatchers("/api/universite/mon-memoire/**").hasRole("ELEVE")
                .requestMatchers(HttpMethod.PUT, "/api/universite/stages/reglage").hasRole(ADMIN)
                .requestMatchers("/api/universite/stages/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.POST, "/api/universite/memoires/*/decision", "/api/universite/memoires/*/autorisation", "/api/universite/memoires/*/autorisation/retrait")
                .hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.PUT, "/api/universite/memoires/*/soutenance").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.POST, "/api/universite/memoires/*/transmission").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/memoires/*/choix").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/memoires/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                // Finances : la scolarité encaisse, saisit les aides et relance ; la direction valide les aides, annule et règle.
                // PaiementService et RemiseService vérifient en plus que ce sont deux personnes différentes.
                .requestMatchers("/api/universite/mes-paiements/**").hasRole("ELEVE")
                .requestMatchers(HttpMethod.PUT, "/api/universite/finances/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/finances/remises/*/*").hasRole(ADMIN)
                .requestMatchers("/api/universite/finances/**").hasAnyRole(ADMIN, SECRETARIAT)
                .requestMatchers(HttpMethod.PUT, "/api/universite/evaluations/reglage").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/evaluations/reglage/exemple").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/evaluations/mes-cours", "/api/universite/evaluations/mes-secondes-corrections/**").hasRole(ENSEIGNANT)
                .requestMatchers(HttpMethod.POST, "/api/universite/evaluations/cours/*/*/verrouiller", "/api/universite/evaluations/cours/*/*/renvoyer",
                        "/api/universite/evaluations/corrections/*/decision").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.POST, "/api/universite/evaluations/cours/*/*/relancer").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers("/api/universite/evaluations/cours/**", "/api/universite/evaluations/epreuves/**")
                        .hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/universite/evaluations/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.GET, "/api/universite/campagnes/**", "/api/universite/candidatures/**",
                        "/api/universite/inscriptions/**", "/api/universite/annees/*/tarifs", "/api/universite/imports/**", "/api/universite/reinscriptions/**",
                        "/api/universite/cartes/**", "/api/universite/departs/**")
                        .hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                // Programmes détaillés : SyllabusService limite l'étudiant à ses formations, et l'enseignant à ses cours pour l'écriture.
                .requestMatchers(HttpMethod.GET, "/api/universite/syllabus/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT, "ELEVE")
                .requestMatchers("/api/universite/syllabus/**").hasAnyRole(ADMIN, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers("/api/universite/equivalences/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.GET, "/api/universite/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers(HttpMethod.POST, "/api/universite/candidatures/*/decision").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.POST, "/api/universite/annees/*/ouvrir", "/api/universite/annees/*/cloturer",
                        "/api/universite/annees/*/courante", "/api/universite/annees/*/reconduire",
                        "/api/universite/inscriptions/*/derogation", "/api/universite/inscriptions/*/prerequis", "/api/universite/departs/*/retour",
                        "/api/universite/inscriptions/*/annuler", "/api/universite/imports/*/annuler", "/api/universite/inscriptions/*/versements/*/annuler").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PUT, "/api/universite/annees/*/tarifs").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/universite/maquettes/*/valider", "/api/universite/maquettes/*/retourner",
                        "/api/universite/maquettes/*/archiver", "/api/universite/maquettes/*/regles").hasRole(ADMIN)
                .requestMatchers("/api/universite/maquettes/**").hasAnyRole(ADMIN, PEDAGOGIQUE)
                .requestMatchers("/api/universite/**").hasAnyRole(ADMIN, SECRETARIAT)

                // --- Élèves et parents : seulement ce que montrent leurs pages. Les dossiers sont en plus limités au leur par SecurityService.
                .requestMatchers("/api/espace-eleve/**").hasAnyRole("ELEVE", "PARENT")
                .requestMatchers(HttpMethod.GET, LECTURES_DU_PERSONNEL).hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
                .requestMatchers(HttpMethod.GET, "/api/paiements-scolarite", "/api/paiements-scolarite/**").hasAnyRole(ADMIN, SECRETARIAT, "PARENT")
                .requestMatchers(HttpMethod.GET, "/api/pieces-justificatives/**").hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE)
                .requestMatchers(HttpMethod.GET, LECTURES_DES_FAMILLES).hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT, "ELEVE", "PARENT")

                // --- Tout le reste : personnel de l'établissement. Une adresse nouvelle est donc fermée aux élèves et aux parents tant qu'elle
                // n'est pas ouverte ci-dessus, et à SUPER_ADMIN, qui n'a que la plateforme et son propre profil ---
                .anyRequest().hasAnyRole(ADMIN, SECRETARIAT, PEDAGOGIQUE, ENSEIGNANT)
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    static boolean ouverteParUnDroit(HttpServletRequest requete) {
        return requete.getAttribute(DROIT_REGLE) instanceof Optional<?> droit && droit.isPresent() && Boolean.TRUE.equals(droit.get());
    }

    /** Null quand aucun droit réglé ne concerne la requête. Lu une fois par requête. */
    private Boolean droitRegle(HttpServletRequest requete) {
        Object connu = requete.getAttribute(DROIT_REGLE);
        if (connu == null) {
            Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
            ExtensionSecurite extension = extensionSecurite.getIfAvailable();
            connu = extension == null || connecte == null ? Optional.empty() : extension.autorise(connecte.getName(), requete.getMethod(), requete.getRequestURI());
            requete.setAttribute(DROIT_REGLE, connu);
        }
        return (Boolean) ((Optional<?>) connu).orElse(null);
    }

    /**
     * La connexion passe par un en-tête, jamais par un cookie : une autre page ne peut donc pas agir au nom de l'utilisateur.
     * CORS_ORIGINES limite en plus les sites admis (séparés par des virgules).
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(origines);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
