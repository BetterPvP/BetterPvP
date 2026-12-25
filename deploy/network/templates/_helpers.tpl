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

{{- /* Who may use the build server. LuckPerms has a database and a login of its own, and reads these itself. */ -}}
{{- define "network.luckPerms" -}}
- name: LUCKPERMS_STORAGE_METHOD
  value: postgresql
- name: LUCKPERMS_DATA_DATABASE
  value: luckperms
- name: LUCKPERMS_DATA_ADDRESS
  valueFrom:
    secretKeyRef: {name: luckperms, key: address, optional: true}
- name: LUCKPERMS_DATA_USERNAME
  valueFrom:
    secretKeyRef: {name: luckperms, key: username, optional: true}
- name: LUCKPERMS_DATA_PASSWORD
  valueFrom:
    secretKeyRef: {name: luckperms, key: password, optional: true}
{{- end }}
