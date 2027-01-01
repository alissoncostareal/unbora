locals {
  buckets = toset(["unbora-fotos", "unbora-backup"])
  day     = 86400
}

resource "cloudflare_r2_bucket" "this" {
  for_each = local.buckets

  account_id = var.account_id
  name       = each.key

  # Fotos das pessoas e backup do banco: o Terraform nunca apaga.
  lifecycle {
    prevent_destroy = true
    ignore_changes  = [location]
  }
}

import {
  for_each = local.buckets
  to       = cloudflare_r2_bucket.this[each.key]
  id       = "${var.account_id}/${each.key}/default"
}

# O provedor nao importa regras de validade: o primeiro apply grava de novo as mesmas que ja existem.
resource "cloudflare_r2_bucket_lifecycle" "backup" {
  account_id  = var.account_id
  bucket_name = cloudflare_r2_bucket.this["unbora-backup"].name

  rules = [
    for name, rule in {
      "diario-30-dias"   = { prefix = "diario/", days = 30 }
      "completo-21-dias" = { prefix = "completo/", days = 21 }
      } : {
      id         = name
      enabled    = true
      conditions = { prefix = rule.prefix }
      delete_objects_transition = {
        condition = { type = "Age", max_age = rule.days * local.day }
      }
    }
  ]
}
