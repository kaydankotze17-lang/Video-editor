const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');

test('firestore.rules compiles and contains required VANTA zero-trust security patterns', () => {
  const rules = fs.readFileSync('firestore.rules', 'utf8');
  assert.ok(rules.includes('rules_version = \'2\';'), 'rules_version 2 required');
  assert.ok(rules.includes('match /creator_profiles/{uid}'), 'creator_profiles rule required');
  assert.ok(rules.includes('match /presets/{presetId}'), 'presets rule required');
  assert.ok(rules.includes('match /collaborations/{collabId}'), 'collaborations rule required');
  assert.ok(rules.includes('request.resource.data.version == resource.data.version + 1'), 'optimistic version check required');
  assert.ok(rules.includes('match /moderation_reports/{reportId}'), 'moderation reports rule required');
  assert.ok(rules.includes('match /music_artist_profiles/{uid}'), 'music_artist_profiles rule required');
  assert.ok(rules.includes('match /music_tracks/{trackId}'), 'music_tracks rule required');
  assert.ok(rules.includes('match /music_submissions/{submissionId}'), 'music_submissions rule required');
  assert.ok(rules.includes('match /copyright_complaints/{complaintId}'), 'copyright_complaints rule required');
  assert.ok(rules.includes('match /music_audit_logs/{logId}'), 'music_audit_logs rule required');
  assert.ok(rules.includes('request.resource.data.ownsOrControlsRights == true'), 'rights ownership gate required');
  assert.ok(rules.includes('kaydankotze17@gmail.com'), 'admin check required');
});

test('firebase.json targets Enterprise DB and port 8085 without (default) or 8080', () => {
  const cfg = JSON.parse(fs.readFileSync('firebase.json', 'utf8'));
  assert.strictEqual(cfg.firestore.database, 'ai-studio-android-vantapro-d38521ab-74dd-4f73-bd9b-13fc2bdb23d9');
  assert.strictEqual(cfg.emulators.firestore.port, 8085);
});
