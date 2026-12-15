/**
 * pm2: EverShop produção (após npm run build).
 *   pm2 start ecosystem.config.cjs
 */
const path = require("path");

const root = __dirname;
const logs = path.join(root, "logs");

module.exports = {
  apps: [
    {
      name: "lab-evershop",
      cwd: root,
      script: path.join(
        root,
        "node_modules/@evershop/evershop/dist/bin/evershop.js",
      ),
      args: "start",
      interpreter: "node",
      windowsHide: true,
      autorestart: true,
      max_restarts: 20,
      min_uptime: "10s",
      kill_timeout: 15000,
      env: {
        NODE_ENV: "production",
        PORT: "3001",
        // Login/admin forms usam URL absoluta; local deve bater com o browser.
        // Em deploy público, troque para https://loja.guardiaofamilia.com.br
        EVERSHOP_HOME_URL: "http://127.0.0.1:3001",
      },
      error_file: path.join(logs, "evershop.err.log"),
      out_file: path.join(logs, "evershop.out.log"),
      merge_logs: true,
      time: true,
    },
  ],
};
