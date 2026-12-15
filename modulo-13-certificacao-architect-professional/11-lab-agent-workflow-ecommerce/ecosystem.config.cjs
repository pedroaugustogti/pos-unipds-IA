/**
 * pm2: inbox poll + consume (produção on-prem, Windows-friendly).
 *   pm2 start ecosystem.config.cjs
 *   pm2 save
 *   pm2-startup install   (módulo pm2-windows-startup) ou pm2 startup
 */
const path = require("path");

const root = __dirname;
const logs = path.join(root, "logs");

module.exports = {
  apps: [
    {
      name: "lab-inbox-poll",
      cwd: root,
      script: path.join(
        root,
        ".claude/skills/inbox-sync/scripts/poll_inbox.mjs",
      ),
      interpreter: "node",
      windowsHide: true,
      autorestart: true,
      max_restarts: 20,
      min_uptime: "10s",
      kill_timeout: 10000,
      env: { NODE_ENV: "production" },
      error_file: path.join(logs, "inbox-poll.err.log"),
      out_file: path.join(logs, "inbox-poll.out.log"),
      merge_logs: true,
      time: true,
    },
    {
      name: "lab-inbox-consume",
      cwd: root,
      script: path.join(
        root,
        ".claude/skills/inbox-consume/scripts/consume_queue.mjs",
      ),
      interpreter: "node",
      windowsHide: true,
      autorestart: true,
      max_restarts: 20,
      min_uptime: "10s",
      kill_timeout: 30000,
      env: { NODE_ENV: "production" },
      error_file: path.join(logs, "inbox-consume.err.log"),
      out_file: path.join(logs, "inbox-consume.out.log"),
      merge_logs: true,
      time: true,
    },
  ],
};
