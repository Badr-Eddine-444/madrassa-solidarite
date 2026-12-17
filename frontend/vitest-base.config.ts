import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    // Le pool vmThreads par défaut de vitest v4 plante (worker killé) sous
    // Node 24 sur Windows avec le runner Angular. Le pool "forks" est plus
    // robuste sur cette plateforme ; il n'a aucun effet sur le code source ni
    // sur le comportement des tests (seul l'isolement d'exécution change).
    pool: 'forks',
  },
});
