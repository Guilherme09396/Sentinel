import { createInterface } from 'node:readline/promises';
import { stdin, stdout } from 'node:process';
import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const dir = dirname(fileURLToPath(import.meta.url));
const server = join(dir, 'server.mjs');
if (!existsSync(server)) {
  console.error('Coloque iniciar-sentinel.mjs na mesma pasta do server.mjs do Sentinel.');
  process.exit(1);
}
function originOf(value) {
  const text = value.trim();
  if (text === 'local') return '';
  const url = new URL(text);
  if (url.protocol !== 'https:' || url.username || url.password || url.pathname !== '/' || url.search || url.hash) {
    throw new Error('Informe somente a origem HTTPS do túnel, sem caminho, parâmetros ou convite.');
  }
  return url.origin;
}
let origin;
if (process.argv[2]) {
  try { origin = originOf(process.argv[2]); }
  catch (e) { console.error('Endereço inválido:', e.message); process.exit(1); }
} else {
  const rl = createInterface({input: stdin, output: stdout});
  try {
    while (origin === undefined) {
      const value = await rl.question('Cole o endereço HTTPS atual do Cloudflare Tunnel (ou digite local): ');
      try { origin = originOf(value); }
      catch { console.log('Endereço inválido. Exemplo: https://exemplo.trycloudflare.com'); }
    }
  } finally { rl.close(); }
}
const env = {...process.env};
if (origin) env.PUBLIC_ORIGIN = origin;
else delete env.PUBLIC_ORIGIN;
console.log('Origem autorizada:', origin || 'acesso local direto');
const child = spawn(process.execPath, [server], {cwd:dir, env, stdio:'inherit'});
child.on('error', e => { console.error('Falha ao iniciar:', e.message); process.exitCode=1; });
child.on('exit', code => { process.exitCode = code ?? 0; });
