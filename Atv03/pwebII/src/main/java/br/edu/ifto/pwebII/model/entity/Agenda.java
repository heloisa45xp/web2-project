package br.edu.ifto.pwebII.model.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "agenda", uniqueConstraints = {
        @UniqueConstraint(name = "uk_agenda_medico_data_horario", columnNames = {"medico_id", "data", "horario"})
})
public class Agenda implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "Selecione o medico.")
    @ManyToOne(optional = false)
    @JoinColumn(name = "medico_id", nullable = false)
    private Medico medico;

    @NotNull(message = "Informe a data da disponibilidade.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(nullable = false)
    private LocalDate data;

    @NotNull(message = "Informe o horario da disponibilidade.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    @Column(nullable = false)
    private LocalTime horario;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusAgenda status = StatusAgenda.DISPONIVEL;

    public Agenda() {
    }

    public Agenda(Medico medico, LocalDate data, LocalTime horario) {
        this.medico = medico;
        this.data = data;
        this.horario = horario;
        this.status = StatusAgenda.DISPONIVEL;
    }

    @PrePersist
    public void prePersist() {
        if (this.status == null) {
            this.status = StatusAgenda.DISPONIVEL;
        }
    }

    public LocalDateTime getDataHora() {
        if (data == null || horario == null) {
            return null;
        }
        return LocalDateTime.of(data, horario);
    }

    public boolean isDisponivel() {
        return status == StatusAgenda.DISPONIVEL;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Medico getMedico() {
        return medico;
    }

    public void setMedico(Medico medico) {
        this.medico = medico;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public LocalTime getHorario() {
        return horario;
    }

    public void setHorario(LocalTime horario) {
        this.horario = horario;
    }

    public StatusAgenda getStatus() {
        return status;
    }

    public void setStatus(StatusAgenda status) {
        this.status = status;
    }
}
