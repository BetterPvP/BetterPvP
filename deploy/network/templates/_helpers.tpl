{{- /* The namespace everything runs in, which is also the prefix of its NATS subjects and buckets */ -}}
{{- define "network.namespace" -}}
{{- with .Values.lane.name -}}
{{- if not (regexMatch "^[a-z][a-z0-9-]{0,30}[a-z0-9]$" .) }}{{ fail (printf "lane name %s is not lowercase letters, digits and dashes" .) }}{{ end -}}
{{- if ne $.Values.postgres "cluster" }}{{ fail "a lane needs postgres cluster, since it uses the main network's" }}{{ end -}}
bpvp-{{ . }}
{{- else -}}
bpvp
{{- end }}
{{- end }}

{{- /* Lanes share the main network's NATS, each under its own prefix */ -}}
{{- define "network.natsUrl" -}}
nats://nats{{ if .Values.lane.name }}.bpvp{{ end }}:4222
{{- end }}

{{- /* A lane's databases sit beside the main network's on the same Postgres */ -}}
{{- define "network.database" -}}
{{- $ := index . 0 -}}
{{ index . 1 }}{{ with $.Values.lane.name }}_{{ . | replace "-" "_" }}{{ end }}
{{- end }}

{{- define "network.image" -}}
{{- $ := index . 0 -}}
{{ $.Values.image.registry }}/{{ index . 1 }}:{{ $.Values.image.tag }}
{{- end }}

{{- define "network.dbSecret" -}}
{{- if eq .Values.postgres "cluster" }}postgres-app
{{- else if eq .Values.postgres "managed" }}postgres-managed
{{- else }}{{ fail "postgres is cluster or managed" }}
{{- end }}
{{- end }}

{{- define "network.dbParams" -}}
{{- if eq .Values.postgres "managed" -}}
{{- /* A transaction pooler can run each transaction on a different connection, so nothing is prepared on the server. */ -}}
sslmode=require&prepareThreshold=0
{{- else -}}
sslmode=prefer
{{- end }}
{{- end }}
