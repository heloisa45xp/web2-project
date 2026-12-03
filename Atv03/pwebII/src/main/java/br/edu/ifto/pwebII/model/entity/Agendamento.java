package br.edu.ifto.pwebII.model.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "agendamento")
public class Agendamento implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "Selecione um horario na agenda.")
    @ManyToOne(optional = false)
    @JoinColumn(name = "agenda_id", nullable = false)
    private Agenda agenda;

    @NotNull(message = "Selecione o paciente.")
    @ManyToOne(optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusAgendamento status = StatusAgendamento.AGENDADO;

    @Size(max = 500, message = "A observacao deve ter no maximo {max} caracteres.")
    @Column(length = 500)
    private String observacao;

    @Column(name = "data_agendamento", nullable = false)
    private LocalDateTime dataAgendamento = LocalDateTime.now();

    @OneToOne(mappedBy = "agendamento")
    private Consulta consulta;

    public Agendamento() {
    }

    public Agendamento(Agenda agenda, Paciente paciente, String observacao) {
        this.agenda = agenda;
        this.paciente = paciente;
        this.observacao = observacao;
        this.status = StatusAgendamento.AGENDADO;
        this.dataAgendamento = LocalDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.dataAgendamento == null) {
            this.dataAgendamento = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = StatusAgendamento.AGENDADO;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Agenda getAgenda() {
        return agenda;
    }

    public void setAgenda(Agenda agenda) {
        this.agenda = agenda;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public void setPaciente(Paciente paciente) {
        this.paciente = paciente;
    }

    public StatusAgendamento getStatus() {
        return status;
    }

    public void setStatus(StatusAgendamento status) {
        this.status = status;
    }

    public String getObservacao() {
        return observacao;
    }

    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    public LocalDateTime getDataAgendamento() {
        return dataAgendamento;
    }

    public void setDataAgendamento(LocalDateTime dataAgendamento) {
        this.dataAgendamento = dataAgendamento;
    }

    public Consulta getConsulta() {
        return consulta;
    }

    public void setConsulta(Consulta consulta) {
        this.consulta = consulta;
    }
}
