variable "account_id" {
  description = "Conta da Cloudflare. E a mesma do PartiuMenu: aqui so entra o que e do Unbora."
  type        = string
}

variable "zone_id" {
  description = "Zona unbora.com.br."
  type        = string
  default     = "14418855147489d173eadc7dc12ff0ed"
}

variable "server_ip" {
  description = "Servidor (k3s) que atende todos os enderecos."
  type        = string
  default     = "173.212.242.9"
}
