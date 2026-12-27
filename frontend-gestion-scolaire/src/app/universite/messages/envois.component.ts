import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subject, catchError, finalize, of, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { CANAUX, FiltreMessages, MessageDto, MessagesDto, ResumeMessagesDto, STATUTS_MESSAGE, StatutMessage, TYPES_MESSAGE, TypeMessage, renvoyable } from './messages.model';
import { MessagesService } from './messages.service';

/** Courriels et SMS : ce qui est parti, ce qui ne l'est pas et pourquoi (EF-POR-06). */
@Component({
  selector: 'app-envois',
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './envois.component.html',
  styleUrls: ['../universite.scss'],
})
export class EnvoisComponent implements OnInit {
  readonly types = TYPES_MESSAGE;
  readonly codesTypes = Object.keys(TYPES_MESSAGE) as TypeMessage[];
  readonly canaux = CANAUX;
  readonly statuts = STATUTS_MESSAGE;
  readonly codesStatuts = Object.keys(STATUTS_MESSAGE) as StatutMessage[];
  readonly renvoyable = renvoyable;
  filtre: FiltreMessages = { statut: '', canal: '', type: '', annonce: '', recherche: '' };
  page = 0;
  messages: MessagesDto | null = null;
  resume: ResumeMessagesDto | null = null;
  ouvert = '';
  envoi = false;
  erreur = '';
  private readonly demandes = new Subject<number>();

  constructor(private service: MessagesService, private route: ActivatedRoute) {
    this.demandes
      .pipe(
        switchMap((page) => {
          this.page = page;
          return this.service.messages(this.filtre, page).pipe(catchError((e: Error) => of(e)));
        }),
        takeUntilDestroyed()
      )
      .subscribe((r) => {
        this.erreur = r instanceof Error ? r.message : '';
        this.messages = r instanceof Error ? null : r;
      });
  }

  ngOnInit(): void {
    this.filtre.annonce = this.route.snapshot.queryParamMap.get('annonce') ?? '';
    this.actualiser(0);
  }

  get nonRemis(): MessageDto[] {
    return this.messages?.lignes.filter(renvoyable) ?? [];
  }

  actualiser(page = this.page): void {
    this.demandes.next(page);
    this.service.resume().subscribe({ next: (r) => (this.resume = r), error: () => undefined });
  }

  renvoyer(messages: MessageDto[]): void {
    this.envoi = true;
    executer(this.service.renvoyer(messages.map((m) => m.id)).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.actualiser();
      const reste = r.impossibles ? `${r.impossibles} ne peuvent pas repartir : la personne n'a pas d'adresse connue, ou le message contenait un code d'accès qui n'est plus gardé.` : '';
      Swal.fire({ icon: r.renvoyes ? 'success' : 'info', title: r.renvoyes ? `${r.renvoyes} message(s) renvoyé(s)` : 'Aucun message renvoyé', text: reste });
    });
  }
}
