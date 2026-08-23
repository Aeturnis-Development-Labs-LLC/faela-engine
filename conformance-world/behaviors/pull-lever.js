// Conformance Behavior (ADR-0001 v2, ADR-0004 Inv. 8c): the smallest command Behavior that proves
// dispatch works end to end — bound to the whole-line command "pull lever", it returns a display
// object that the engine renders to the actor. No world access needed; only the context half of ctx.
function execute(ctx) {
  return {
    title: 'A lever',
    body: ctx.actor.getName() + ' pulls the lever. Somewhere far off, a bell rings once.'
  };
}
