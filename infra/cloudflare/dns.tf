locals {
  # Endereco => registro que ja existe na Cloudflare.
  hosts = {
    "unbora.com.br"          = "7a244a562760c42200504fe7f88ecb65"
    "www.unbora.com.br"      = "fdfd4e3189b200f0379a8f0924890558"
    "api.unbora.com.br"      = "8bcd4ef7966c35ef1994d4cfc8204005"
    "admin.unbora.com.br"    = "d08f636a9b996f9d91fc6caf88b35e15"
    "business.unbora.com.br" = "f1d853321d38e8b919fddd78659c3785"
  }
}

resource "cloudflare_dns_record" "host" {
  for_each = local.hosts

  zone_id = var.zone_id
  name    = each.key
  type    = "A"
  content = var.server_ip
  proxied = true
  ttl     = 1
}

import {
  for_each = local.hosts
  to       = cloudflare_dns_record.host[each.key]
  id       = "${var.zone_id}/${each.value}"
}

# E-mail que nao vier assinado pelo dominio e recusado. Qualquer servico de envio precisa do DKIM antes.
resource "cloudflare_dns_record" "dmarc" {
  zone_id = var.zone_id
  name    = "_dmarc.unbora.com.br"
  type    = "TXT"
  content = "\"v=DMARC1; p=reject;\""
  proxied = false
  ttl     = 1
}

import {
  to = cloudflare_dns_record.dmarc
  id = "${var.zone_id}/bf9e35d215bcae92fa60cc05a67ef81c"
}

# Os registros MX, SPF e cf2024-1._domainkey sao criados e travados pelo Email Routing: ficam de fora.
