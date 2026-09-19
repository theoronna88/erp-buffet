package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Passo;
import com.suxberger.erp.instalador.Pastas;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Backup do banco ({@code pg_dump}) em tarefas agendadas do Windows, como SYSTEM, nos horários escolhidos, apagando
 * os arquivos mais velhos que o prazo; e o script de restauração. Roda um primeiro backup para conferir.
 */
public class AgendarBackup implements Passo {

    static final String PASTA_DAS_TAREFAS = "ERP Buffet";
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    @Override
    public String nome() {
        return "Agendar o backup";
    }

    @Override
    public void executar(Contexto contexto) {
        Pastas pastas = contexto.pastas();
        Arquivos.criarPasta(pastas.backup());
        Arquivos.gravar(pastas.scripts().resolve("backup.cmd"), backup(contexto), Arquivos.WINDOWS);
        Arquivos.gravar(pastas.scripts().resolve("restaurar.cmd"), restaurar(contexto), Arquivos.WINDOWS);

        List<LocalTime> horarios = contexto.respostas().horariosDeBackup();
        for (int i = 0; i < horarios.size(); i++) {
            contexto.exigir(
                    "Não foi possível agendar o backup",
                    "schtasks",
                    "/Create",
                    "/F",
                    "/TN",
                    PASTA_DAS_TAREFAS + "\\Backup " + (i + 1),
                    "/SC",
                    "DAILY",
                    "/ST",
                    HORA.format(horarios.get(i)),
                    "/RU",
                    "SYSTEM",
                    "/RL",
                    "HIGHEST",
                    "/TR",
                    "\"" + pastas.scripts().resolve("backup.cmd") + "\"");
        }
        contexto.exigir(
                "O primeiro backup falhou",
                "cmd",
                "/c",
                pastas.scripts().resolve("backup.cmd").toString());
        contexto.registrar("Backups em " + pastas.backup() + ", guardados por "
                + contexto.respostas().diasDeBackup() + " dias.");
    }

    static String backup(Contexto contexto) {
        Pastas pastas = contexto.pastas();
        return """
                @echo off
                rem ERP Buffet - backup do banco (gravado pelo instalador). Agendado em Tarefas Agendadas > %s.
                setlocal
                set PGPASSFILE=%s
                set DESTINO=%s
                for /f %%%%i in ('powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmm"') do set CARIMBO=%%%%i
                "%s" -h localhost -p %d -U buffet -F c -f "%%DESTINO%%\\buffet-%%CARIMBO%%.dump" buffet
                if errorlevel 1 (
                  echo %%date%% %%time%% FALHOU >> "%%DESTINO%%\\backup.log"
                  exit /b 1
                )
                echo %%date%% %%time%% ok buffet-%%CARIMBO%%.dump >> "%%DESTINO%%\\backup.log"
                forfiles /p "%%DESTINO%%" /m buffet-*.dump /d -%d /c "cmd /c del @path" 2>nul
                exit /b 0
                """.formatted(
                        PASTA_DAS_TAREFAS,
                        pastas.senhaDoBackup(),
                        pastas.backup(),
                        pastas.bin("pg_dump"),
                        contexto.portaDoBanco(),
                        contexto.respostas().diasDeBackup());
    }

    static String restaurar(Contexto contexto) {
        Pastas pastas = contexto.pastas();
        return """
                @echo off
                rem ERP Buffet - restaura um backup: restaurar.cmd "caminho\\buffet-AAAAMMDD-HHMM.dump"
                rem Para o servidor, recria o banco a partir do arquivo e inicia o servidor de novo.
                setlocal
                if "%%~1"=="" (
                  echo Informe o arquivo de backup. Ex.: restaurar.cmd "%s\\buffet-20260919-2330.dump"
                  exit /b 1
                )
                set PGPASSFILE=%s
                echo Isto SUBSTITUI todos os dados atuais pelos do arquivo %%~1.
                choice /M "Continuar"
                if errorlevel 2 exit /b 1
                "%s" stop
                "%s" -h localhost -p %d -U buffet -d buffet --clean --if-exists --no-owner -1 "%%~1"
                if errorlevel 1 (
                  echo A restauracao falhou; o servidor continua parado. Veja a mensagem acima.
                  exit /b 1
                )
                "%s" start
                echo Restaurado. O servidor esta iniciando.
                """.formatted(
                        pastas.backup(),
                        pastas.senhaDoBackup(),
                        pastas.servico(),
                        pastas.bin("pg_restore"),
                        contexto.portaDoBanco(),
                        pastas.servico());
    }
}
