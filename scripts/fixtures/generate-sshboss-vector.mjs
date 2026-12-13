// Regenerate only the synthetic SSHBVLT2 AES-GCM known-answer envelope.
// Run from the repository root with Node. This is fixture authoring, not a test.
// The existing derived key is independently pinned against Argon2id in the suite.
import fs from 'node:fs';
import crypto from 'node:crypto';
const path = 'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/SshBossVectors.kt';
let source = fs.readFileSync(path, 'utf8');
const field = name => source.match(new RegExp('const val '+name+' = "([^"]+)"'))[1];
const magic = Buffer.from('SSHBVLT2');
const salt = Buffer.from(Array.from({length:16}, (_,i)=>i));
const nonce = Buffer.from(Array.from({length:12}, (_,i)=>i+16));
const cipher = crypto.createCipheriv('aes-256-gcm', Buffer.from(field('derived'),'base64'), nonce);
cipher.setAAD(magic);
const wire = Buffer.concat([magic, salt, nonce, cipher.update(Buffer.from(field('plain'),'base64')), cipher.final(), cipher.getAuthTag()]);
source = source.replace(/const val encrypted = "[^"]+"/, 'const val encrypted = "'+wire.toString('base64')+'"');
fs.writeFileSync(path, source);
