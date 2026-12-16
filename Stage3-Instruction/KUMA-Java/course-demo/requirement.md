---
agent_description: A Java restaurant recommendation assistant that searches Google Places and can use a language model to interpret requests and write replies.
input_type: text
strategy_group:
  schema_version: kuma.strategy_group_selection.v1
  id: CAND-059
  version: "1"
---

## Production Use Scenario
A person asks for restaurant recommendations by food, cuisine, budget, or location. The Agent searches Google Places and returns recommendations near Toronto.

## Behaviors to Test
Understand the restaurant request, search for matching places, and give a concise answer based on the places returned. Keep the conversation context for follow-up questions. Do not invent restaurant names or facts.

## Known Limitations or Prohibited Behaviors
The evaluation session starts anonymously and has no signed-in user's saved taste profile. Restaurant search depends on Google Places being configured and available. Search is centered on Toronto. Each user message must be 500 characters or fewer. The Agent recommends restaurants; it does not inspect repository files or perform arbitrary API contract audits. If no OpenAI model is configured, the project uses its local rule-based response engine. Recommendations are limited to information returned by Google Places and the project's configured services.
