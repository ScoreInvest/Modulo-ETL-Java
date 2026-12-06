#!/usr/bin/env bash

set -u

PASTA="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$PASTA/logs" || exit 1

executar() (
    acao="$1"

    # Impede que o menu e o cron executem ao mesmo tempo.
    exec 9>"$PASTA/.atualizacoes.lock" || exit 1

    if ! flock -n 9; then
        echo "Já existe uma atualização em execução."
        exit 1
    fi

    
    set -o pipefail

    sudo -n /usr/bin/docker run --rm \
        --network scoreinvest-net \
        --mount "type=bind,source=$PASTA/cotacoes.xlsx,target=/app/cotacoes.xlsx,readonly" \
        img-java \
        java -Xmx1536m -cp "app.jar:dependency/*" \
        org.invest.Main "$acao" \
        2>&1 | tee -a "$PASTA/logs/atualizacoes.log"
)

# Execução automática: sem perguntas.
if [[ $# -gt 0 ]]; then
    if [[ $# -eq 1 && "$1" == "verificar" ]]; then
        executar verificar
        exit $?
    fi

    echo "Uso: $0 [verificar]"
    exit 2
fi

while true; do
    printf '\n=== SCOREINVEST — ATUALIZAÇÕES ===\n'
    printf '1. Verificar novas cotações\n'
    printf '2. Importar novas cotações\n'
    printf '3. Consultar logs recentes\n'
    printf '0. Sair\n\n'

    read -r -p "Escolha uma opção: " opcao || exit 0

    case "$opcao" in
        1)
            executar verificar
            ;;
        2)
            read -r -p \
                "Importar até 1.000 cotações novas? [s/N]: " resposta \
                || exit 0

            case "$resposta" in
                s|S|sim|SIM)
                    executar importar
                    ;;
                *)
                    echo "Importação cancelada."
                    ;;
            esac
            ;;
        3)
            if [[ -f "$PASTA/logs/atualizacoes.log" ]]; then
                tail -n 40 "$PASTA/logs/atualizacoes.log"
            else
                echo "Nenhum log disponível."
            fi
            ;;
        0)
            exit 0
            ;;
        *)
            echo "Opção inválida."
            ;;
    esac
done
