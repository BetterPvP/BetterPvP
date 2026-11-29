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
