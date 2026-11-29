{{- /*
An Application for one chart from .Values.charts, with value files from deploy/values in this repo.
Takes a dict: root, name, namespace, release (defaults to name), files, values, ignore.
Nothing waits on another app: an app whose CRDs are not there yet fails and retries until they are.
*/ -}}
{{- define "platform.app" -}}
{{- $v := .root.Values -}}
{{- $chart := index $v.charts .name -}}
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: {{ .name }}
  namespace: argocd
spec:
  project: default
  destination:
    server: https://kubernetes.default.svc
    namespace: {{ .namespace }}
  sources:
    - repoURL: {{ $chart.repo }}
      targetRevision: {{ $chart.version }}
      {{- if $chart.path }}
      path: {{ $chart.path }}
      {{- else }}
      chart: {{ $chart.chart }}
      {{- end }}
      helm:
        releaseName: {{ .release | default .name }}
        {{- with .files }}
        valueFiles:
          {{- range . }}
          - $values/deploy/values/{{ . }}
          {{- end }}
        {{- end }}
        {{- with .values }}
        valuesObject:
          {{- toYaml . | nindent 10 }}
        {{- end }}
    - repoURL: {{ $v.repo }}
      targetRevision: {{ $v.revision }}
      ref: values
  {{- with .ignore }}
  ignoreDifferences:
    {{- toYaml . | nindent 4 }}
  {{- end }}
  syncPolicy:
    automated:
      prune: true
      selfHeal: true
    syncOptions:
      - CreateNamespace=true
      - ServerSideApply=true
      {{- if .ignore }}
      - RespectIgnoreDifferences=true
      {{- end }}
    retry:
      limit: -1
      # A retry takes the newest commit, so a fix pushed while an app keeps failing is picked up.
      refresh: true
      backoff:
        duration: 20s
        factor: 2
        maxDuration: 3m
{{- end }}
