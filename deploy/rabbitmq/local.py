"""Lance une distribution RabbitMQ/Erlang extraite, sans service système.

ERLANG_HOME et RABBITMQ_HOME doivent désigner les distributions installées.
Les données locales et le cookie du nœud restent dans SANTE_RABBITMQ_DATA.
"""
import os
from pathlib import Path
import secrets
import sys


def main():
    action = sys.argv[1] if len(sys.argv) == 2 else ""
    if action not in ("start", "stop", "status"):
        raise SystemExit("Usage : python3 deploy/rabbitmq/local.py start|stop|status")
    erlang = Path(os.environ["ERLANG_HOME"]).resolve()
    rabbit = Path(os.environ["RABBITMQ_HOME"]).resolve()
    data = Path(os.environ.get("SANTE_RABBITMQ_DATA", ".local/rabbitmq")).resolve()
    data.mkdir(parents=True, exist_ok=True)
    cookie = data / "node.cookie"
    if not cookie.exists():
        with cookie.open("x", opener=lambda path, flags: os.open(path, flags, 0o600)) as stream:
            stream.write(secrets.token_hex(32))
    config = data / "rabbitmq.conf"
    if not config.exists():
        config.write_text("listeners.tcp.1 = 127.0.0.1:5672\n"
                          "management.tcp.ip = 127.0.0.1\nmanagement.tcp.port = 15672\n")
    (data / "enabled_plugins").write_text("[rabbitmq_management].\n")
    env = dict(os.environ,
               PATH=str(erlang / "bin") + os.pathsep + os.environ["PATH"],
               ERL_FLAGS="-setcookie " + cookie.read_text().strip() + " +S 2:2",
               RABBITMQ_CTL_ERL_ARGS="-setcookie " + cookie.read_text().strip() + " +S 2:2",
               ERL_CRASH_DUMP=str(data / "erl_crash.dump"),
               RABBITMQ_NODENAME="sante_sprint3@localhost",
               RABBITMQ_CONFIG_FILE=str(data / "rabbitmq"),
               RABBITMQ_ENABLED_PLUGINS_FILE=str(data / "enabled_plugins"),
               RABBITMQ_MNESIA_BASE=str(data / "mnesia"),
               RABBITMQ_LOG_BASE=str(data / "log"),
               RABBITMQ_PID_FILE=str(data / "rabbitmq.pid"))
    command = ([str(rabbit / "sbin/rabbitmq-server")] if action == "start" else
               [str(rabbit / "sbin/rabbitmqctl"), "shutdown" if action == "stop" else "status"])
    os.execve(command[0], command, env)


if __name__ == "__main__":
    main()
