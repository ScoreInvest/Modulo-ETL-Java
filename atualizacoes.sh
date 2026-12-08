#!/usr/bin/env bash

set -u
set -o pipefail

PASTA="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

mkdir -p "$PASTA/logs" || exit 1

executar() (
    exec 9>"$PASTA/.atualizacoes.lock" || exit 1

    if ! flock -n 9; then
        echo "Já existe uma verificação em execução."
        exit 1
    fi

    for arquivo in \
        "$PASTA/cotacoes.xlsx" \
        /home/ubuntu/scoreinvest-config/.env \
        /home/ubuntu/simbiose-container/.env
    do
        if [[ ! -r "$arquivo" ]]; then
            echo "Arquivo ausente ou sem leitura: $arquivo"
            exit 1
        fi
    done

    sudo -n /usr/bin/docker run --rm \
        --network scoreinvest-config_scoreinvest \
        --env-file /home/ubuntu/scoreinvest-config/.env \
        --env-file /home/ubuntu/simbiose-container/.env \
        -e DB_HOST=ctr-userdata \
        -e DB_PORT=3306 \
        -e DB_USER=root \
        -e TZ=America/Sao_Paulo \
        --mount "type=bind,source=$PASTA/cotacoes.xlsx,target=/app/cotacoes.xlsx,readonly" \
        sevenn777/meu_java:v2 \
        java -Xmx1536m -cp "app.jar:dependency/*" \
        org.invest.Main verificar \
        2>&1 | tee -a "$PASTA/logs/atualizacoes.log"
)

if [[ $# -gt 0 ]]; then
    if [[ $# -ne 1 || "$1" != "verificar" ]]; then
        echo "Uso: $0 [verificar]"
        exit 2
    fi

    executar
    exit $?
fi

while true; do
    printf '\n=== SCOREINVEST — VERIFICAÇÃO ===\n'
    printf '1. Verificar cotações\n'
    printf '2. Consultar logs\n'
    printf '0. Sair\n'

    read -r -p "Escolha uma opção: " opcao || exit 0

    case "$opcao" in
        1)
            executar
            ;;
        2)
            tail -n 40 "$PASTA/logs/atualizacoes.log"
            ;;
        0)
            exit 0
            ;;
        *)
            echo "Opção inválida."
            ;;
    esac
done