package br.edu.ifto.pwebII.model.entity;

public enum StatusAgenda {
    DISPONIVEL("Disponível"),
    AGENDADO("Agendado");

    private final String descricao;

    StatusAgenda(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
